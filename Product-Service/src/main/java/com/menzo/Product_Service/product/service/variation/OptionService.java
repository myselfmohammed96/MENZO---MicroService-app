package com.menzo.Product_Service.product.service.variation;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.AbbreviationGenerator;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.variation.VariationRequests.OptionRequest;
import com.menzo.Product_Service.product.dto.variation.VariationResponses.OptionResponse;
import com.menzo.Product_Service.product.entity.variation.Variation;
import com.menzo.Product_Service.product.entity.variation.VariationOption;
import com.menzo.Product_Service.repository.product.VariationOptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class OptionService {

    static final UUID NONE = new UUID(0L, 0L);
    private static final Pattern HEX = Pattern.compile("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$");
    private static final Pattern RGB = Pattern.compile("^(?:rgb\\s*\\()?\\s*(\\d{1,3})\\s*[, ]\\s*(\\d{1,3})\\s*[, ]\\s*(\\d{1,3})\\s*\\)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SIZE_CODE = Pattern.compile("^[A-Z0-9]{1,5}$");

    private final VariationUtilProvider util;
    private final SystemVariationService systemVariationService;
    private final VariationOptionRepository optionRepo;


    /**
     * Provide options list of given variation ID
     * search & dynamic isActive check included
     */
    @Transactional(readOnly = true)
    public List<OptionResponse> listOptions(UUID vId, String search, Boolean active) {
        Variation variation = util.variation(vId);
        String searchKey = Text.normalizeKey(search);
        return optionRepo.findLiveByVariations(List.of(vId)).stream()
                .filter(o -> active == null || o.isActive() == active)
                .filter(o -> searchKey.isEmpty() || o.getValueKey().contains(searchKey) || o.getCode().toLowerCase(Locale.ROOT).contains(searchKey))
                .map(o -> util.toOptionResponse(o, variation))
                .toList();
    }


    /**
     * Create new option
     */
    @Transactional
    public OptionResponse createOption(UUID vId, OptionRequest request) {
        Variation variation = util.variation(vId);
        return util.toOptionResponse(newOption(
                variation,
                request.value(),
                request.code(),
                request.hexCode(),
                request.rgb(),
                request.active() == null || request.active()
        ), variation);
    }


    /**
     * Update option
     */
    @Transactional
    public OptionResponse updateOption(UUID optId, OptionRequest request) {
        VariationOption option = option(optId);
        Variation variation = option.getVariation();
        String value = Validators.name(
                "value",
                "Value",
                request.value(),
                1,
                40
        );
        String key = Text.normalizeKey(value);

        //  throw if another option for the same variation exists with the same name
        if (optionRepo.existsLiveValue(variation.getVariationId(), key, optId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + value + "' already exists in " + variation.getVariationName() + ".");
        }

        //  updating code
        if (request.code() != null && !request.code().isBlank()) {
            String code = normalizeCode(request.code());
            if (!code.equals(option.getCode())) {
                if (optionRepo.skuUsage(optId) > 0) {
                    throw new CatalogException(ErrorCode.IN_USE, "This code is already part of product SKUs and can no longer be changed.");
                }
                ensureCodeFree(variation, code, optId);
                option.setCode(code);
            }
        }

        //  updating hex (if it is color option)
        if (Variation.COLOR.equals(variation.getSystemKey())) {
            String hex = hex(request.hexCode(), request.rgb(), true);
            if (!hex.equals(option.getHexCode())) {
                ensureHexFree(variation, hex, optId);
                option.setHexCode(hex);
            }
        } else if ((request.hexCode() != null && !request.hexCode().isBlank()) || (request.rgb() != null && !request.rgb().isBlank())) {
            throw CatalogException.invalid("hexCode", "Only colors have a color code.");
        }

        //  updating option value
        option.setOptionValue(value);
        option.setValueKey(key);
        if (request.active() != null) {
            option.setActive(request.active());
        }
        saveOption(option);
        return util.toOptionResponse(option, variation);
    }


    /**
     * Update option status
     */
    @Transactional
    public OptionResponse setOptionStatus(UUID optId, boolean active) {
        VariationOption option = option(optId);
        option.setActive(active);                                   // hides it from new products; existing products keep it
        return util.toOptionResponse(option, option.getVariation());
    }


    /**
     * Delete option (soft)
     */
    @Transactional
    public void deleteOption(UUID optId) {
        VariationOption option = option(optId);
        long used = optionRepo.liveUsage(optId);
        //  throw if option is in use
        if (used > 0) {
            throw new CatalogException(ErrorCode.IN_USE, "'" + option.getOptionValue() + "' is used by " + used
                    + " product record" + (used == 1 ? "" : "s") + ". Deactivate it instead to stop using it for new products.");
        }
        option.setDeleted(true);
        option.setActive(false);
        option.setDeletedAt(LocalDateTime.now());
        option.setDeleteToken(Text.newDeleteToken());
        log.info("Option soft-deleted, id={}", optId);
    }


    /**
     * Provide option by option ID
     */
    private VariationOption option(UUID optId) {
        return optionRepo.findLiveById(optId)
                .orElseThrow(() -> new CatalogException(ErrorCode.OPTION_NOT_FOUND, "Option not found."));
    }


    //  -------------------------------------------------------- helpers

    /**
     * Create new option
     */
    VariationOption newOption(Variation variation,
                              String valueRaw,
                              String codeRaw,
                              String hexRaw,
                              String rgbRaw,
                              boolean active) {
        String value = Validators.name(
                "value",
                variation.isSystem() && Variation.COLOR.equals(variation.getSystemKey()) ? "Colour name" : "Value",
                valueRaw,
                1,
                40
        );
        String key = Text.normalizeKey(value);
        boolean isColor = Variation.COLOR.equals(variation.getSystemKey());

        //  get unique hex, if it is color option
        String hex = null;
        if (isColor) {
            hex = hex(hexRaw, rgbRaw, true);
            Optional<VariationOption> hexOption = optionRepo.findLiveByHex(variation.getVariationId(), hex);
            //  throw if option with hex is already present
            if (hexOption.isPresent()) {
                throw new CatalogException(ErrorCode.DUPLICATE_COLOR, "A colour with this colour code already exists: " + hexOption.get().getOptionValue() + ".")
                        .withData(util.toOptionResponse(hexOption.get(), variation));
            }
        } else if ((hexRaw != null && !hexRaw.isBlank()) || (rgbRaw != null && !rgbRaw.isBlank())) {
            //  throw if color code (hex or rgb) is provided for non-color option
            throw CatalogException.invalid("hexCode", "Only colors have a color code.");
        }

        // throw if option in variation already exists (duplicate)
        if (optionRepo.existsLiveValue(variation.getVariationId(), key, NONE)) {
            VariationOption existing = optionRepo.findLiveByVariations(List.of(variation.getVariationId())).stream()
                    .filter(x -> x.getValueKey().equals(key))
                    .findFirst()
                    .orElse(null);
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + value + "' already exists in " + variation.getVariationName() + ".")
                    .withData(existing == null ? null : util.toOptionResponse(existing, variation));
        }

        //  get unique & normalized code
        String code;
        if (codeRaw != null && !codeRaw.isBlank()) {
            code = normalizeCode(codeRaw);
            ensureCodeFree(variation, code, NONE);
        } else {
            code = generateCode(variation, value);
        }

        //  create & save new option
        VariationOption o = new VariationOption();
        o.setVariation(variation);
        o.setOptionValue(value);
        o.setValueKey(key);
        o.setCode(code);
        o.setHexCode(hex);
        o.setSortOrder(optionRepo.maxSortOrder(variation.getVariationId()) + 1);
        o.setActive(active);
        saveOption(o);
        log.info("Option created, variation={}, id={}", variation.getVariationName(), o.getOptionId());
        return o;
    }


    /**
     * generate code
     */
    private String generateCode(Variation variation, String value) {
        if (Variation.SIZE.equals(variation.getSystemKey())) {
            String compact = value.toUpperCase(Locale.ROOT)
                    .replaceAll("\\s+", "");
            if (SIZE_CODE.matcher(compact).matches() && !systemVariationService.codeTaken(variation, compact, NONE)) {
                return compact;                                // XL -> XL, 32 -> 32
            }
        }
        int max = Variation.COLOR.equals(variation.getSystemKey()) ? 4 : 5;
        return AbbreviationGenerator.suggest(value, max, 1, c -> systemVariationService.codeTaken(variation, c, NONE)).get(0);
    }


    /**
     * normalize code
     */
    private String normalizeCode(String raw) {
        String code = Text.clean(raw).toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9]{1,6}$")) {
            throw CatalogException.invalid("code", "Code must be 1-6 letters or digits.");
        }
        return code;
    }


    /**
     * ensure code is free (throw if taken)
     */
    private void ensureCodeFree(Variation variation, String code, UUID exclude) {
        if (systemVariationService.codeTaken(variation, code, exclude)) {
            throw new CatalogException(ErrorCode.DUPLICATE_ABBREVIATION, "Code '" + code + "' is already used.");
        }
    }


    /**
     * normalize hex & rgb
     *   Accepts -> "#1a2b3c", "1A2B3C", "#abc", "255,0,0", "rgb(255, 0, 0)".
     *   Returns -> "#RRGGBB".
     */
    static String hex(String hexRaw, String rgbRaw, boolean required) {
        boolean hasHex = hexRaw != null && !hexRaw.isBlank();
        boolean hasRgb = rgbRaw != null && !rgbRaw.isBlank();
        //  ensure, either hex or rgb is sent, not both
        if (hasHex == hasRgb) {
            if (!hasHex && !required) {
                return null;
            }
            throw CatalogException.invalid("hexCode", hasHex ? "Send either hexCode or rgb, not both." : "Colour code (hex or RGB) is required.");
        }
        //  normalize hex
        if (hasHex) {
            Matcher m = HEX.matcher(hexRaw.trim());
            if (!m.matches()) {
                throw CatalogException.invalid("hexCode", "Invalid hex colour. Example: #1A2B3C");
            }
            String h = m.group(1).toUpperCase(Locale.ROOT);
            if (h.length() == 3) {
                h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            }
            return "#" + h;
        }
        //  normalize rgb
        Matcher m = RGB.matcher(rgbRaw.trim());
        if (!m.matches()) {
            throw CatalogException.invalid("rgb", "Invalid RGB colour. Example: 26,43,60");
        }
        int[] c = {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))};
        for (int x : c) {
            if (x > 255) {
                throw CatalogException.invalid("rgb", "RGB values must be 0-255.");
            }
        }
        return String.format("#%02X%02X%02X", c[0], c[1], c[2]);
    }


    /**
     * ensure hex code is free (throw if taken)
     */
    private void ensureHexFree(Variation variation, String hex, UUID exclude) {
        optionRepo.findLiveByHex(variation.getVariationId(), hex)
                .filter(x -> !x.getOptionId().equals(exclude))
                .ifPresent(x -> {
                    throw new CatalogException(ErrorCode.DUPLICATE_COLOR, "A colour with this colour code already exists: " + x.getOptionValue() + ".")
                            .withData(util.toOptionResponse(x, variation));
                });
    }


    /**
     * save and flush option
     */
    private void saveOption(VariationOption option) {
        try {
            optionRepo.saveAndFlush(option);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "That value, code or colour was just added by someone else.", ex);
        }
    }
}
