package com.menzo.Product_Service.product.service;

import com.menzo.Product_Service.global.exception.CatalogException;
import com.menzo.Product_Service.global.exception.ErrorCode;
import com.menzo.Product_Service.product.common.Jpql;
import com.menzo.Product_Service.product.common.Text;
import com.menzo.Product_Service.product.common.Validators;
import com.menzo.Product_Service.product.dto.CompanyDtos.CompanyResponse;
import com.menzo.Product_Service.product.dto.CompanyDtos.CompanyRequest;
import com.menzo.Product_Service.product.dto.PageData;
import com.menzo.Product_Service.product.entity.product.Company;
import com.menzo.Product_Service.repository.product.CompanyRepository;
import com.menzo.Product_Service.repository.product.ProductRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Companies -> manufacturers & packers
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyService {

//    private static final UUID NONE = new UUID(0L, 0L);

    private final CompanyRepository companyRepo;
    private final ProductRepository productRepo;

    @PersistenceContext
    private EntityManager manager;


    //  -------------------------------------------------------------------- command methods

    /**
     * Create new company
     */
    @Transactional
    public CompanyResponse create(UUID adminId, CompanyRequest request) {
        String name = Validators.name(
                "name",
                "Company name",
                request.name(),
                2,
                120
        );
        String key = Text.normalizeKey(name);
        //  check for duplicate
        companyRepo.findLiveByKey(key).ifPresent(existing -> {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + existing.getCompanyName() + "' already exists.").withData(buildResponse(existing));
        });
        //  create & save
        Company company = new Company();
        company.setCompanyName(name);
        company.setNameKey(key);
        company.setAddress(Validators.optionalText("address", "Address", request.address(), 300));
        company.setCreatedBy(adminId);
        try {
            companyRepo.saveAndFlush(company);
        } catch (DataIntegrityViolationException ex) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "That company was just added by someone else. Please search again.", ex);
        }
        log.info("Company created, id={}", company.getCompanyId());
        return buildResponse(company);
    }


    /**
     * Update company
     */
    @Transactional
    public CompanyResponse update(UUID companyId, CompanyRequest request) {
        Company company = provideCompany(companyId);
        String name = Validators.name(
                "name",
                "Company name",
                request.name(),
                2,
                120
        );
        String key = Text.normalizeKey(name);
        //  check for duplicate name
        if (companyRepo.existsLiveName(key, companyId)) {
            throw new CatalogException(ErrorCode.DUPLICATE_NAME, "'" + name + "' already exists.");
        }
        //  update
        company.setCompanyName(name);
        company.setNameKey(key);
        company.setAddress(Validators.optionalText("address", "Address", request.address(), 300));
        return buildResponse(company);
    }


    /**
     * Delete company (soft)
     * delete only when not in use
     */
    @Transactional
    public void delete(UUID companyId) {
        Company company = provideCompany(companyId);
        //  throw if company is in use
        long used = productRepo.countLiveByCompany(companyId);
        if (used > 0) {
            throw new CatalogException(ErrorCode.IN_USE, "'" + company.getCompanyName() + "' is used by " + used + " product" + (used == 1 ? "" : "s") + ".");
        }
        //  delete if company is not in use
        company.setDeleted(true);
        company.setActive(false);
        company.setDeletedAt(LocalDateTime.now());
        company.setDeleteToken(Text.newDeleteToken());
    }


    //  -------------------------------------------------------------- query methods

    /**
     * Get company by company ID
     */
    @Transactional(readOnly = true)
    public CompanyResponse get(UUID companyId) {
        return buildResponse(provideCompany(companyId));
    }


    /**
     * Provide companies listing
     */
    @Transactional(readOnly = true)
    public PageData<CompanyResponse> list(String search, Integer pageNo, Integer sizeNo) {
        int page = PageData.normalizePage(pageNo);
        int size = PageData.normalizeSize(sizeNo, 20, 100);
        //  building predicates
        Jpql q = new Jpql().and("c.deleted = FALSE");
        String s = Text.clean(search);
        if (s != null && !s.isEmpty()) {
            q.and("LOWER(c.companyName) LIKE :s escape '\\'", "s", "%" + Text.likeEscape(s.toLowerCase(Locale.ROOT)) + "%");
        }
        //  query build & db access
        long total = q.apply(manager.createQuery("SELECT COUNT(c) FROM Company c" + q.where(), Long.class)).getSingleResult();
        List<Company> rows = q.apply(manager.createQuery("SELECT c FROM Company c" + q.where() + " ORDER BY c.companyName", Company.class))
                .setFirstResult(page * size)
                .setMaxResults(size)
                .getResultList();
        return PageData.of(
                rows.stream().map(this::buildResponse).toList()
                , page
                , size
                , total
        );
    }


    //  ------------------------------------------------------------------------------- helpers

    /**
     * Provides live & active company by company ID
     * field -> for which company is being provided (manufacturer/packer)
     */
    @Transactional(readOnly = true)
    public Company provideActiveCompany(UUID companyId, String field) {
        return companyRepo.findLiveById(companyId)
                .filter(Company::isActive)
                .orElseThrow(() -> CatalogException.invalid(field, "Unknown or inactive company."));
    }


    /**
     * provides live company by company ID
     */
    private Company provideCompany(UUID companyId) {
        return companyRepo.findLiveById(companyId)
                .orElseThrow(() -> new CatalogException(ErrorCode.COMPANY_NOT_FOUND, "Company not found."));
    }


    /**
     * builds company response
     */
    private CompanyResponse buildResponse(Company company) {
        return new CompanyResponse(
                company.getCompanyId(),
                company.getCompanyName(),
                company.getAddress(),
                company.isActive(),
                company.getCreatedAt()
        );
    }
}
