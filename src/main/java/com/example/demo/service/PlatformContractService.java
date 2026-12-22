package com.example.demo.service;

import com.example.demo.model.PlatformContract;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.PlatformContractRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PlatformContractService {

    private final PlatformContractRepository contractRepository;
    private final UserAccountRepository userAccountRepository;
    private final PlatformValidationService validationService;
    private final AuditLogService auditLogService;
    private final VendorNotificationRepository notificationRepository;

    @Autowired(required = false)
    private in.sp.main.repository.CastingCompanyRepository castingCompanyRepository;

    @Autowired(required = false)
    private com.talentplatform.brand.repository.BrandProfileRepository brandProfileRepository;

    public PlatformContractService(
            PlatformContractRepository contractRepository,
            UserAccountRepository userAccountRepository,
            PlatformValidationService validationService,
            AuditLogService auditLogService,
            VendorNotificationRepository notificationRepository
    ) {
        this.contractRepository = contractRepository;
        this.userAccountRepository = userAccountRepository;
        this.validationService = validationService;
        this.auditLogService = auditLogService;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForUser(UserAccount actor, String relatedModule, Long relatedRecordId) {
        List<PlatformContract> list;
        if (relatedModule != null && !relatedModule.isBlank() && relatedRecordId != null) {
            list = contractRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(relatedModule.trim().toUpperCase(), relatedRecordId);
            if (actor.getRole() != UserRole.ADMIN) {
                list = list.stream()
                        .filter(c -> c.getFirstParty().getId().equals(actor.getId()) || c.getSecondParty().getId().equals(actor.getId()))
                        .toList();
            }
        } else {
            list = (actor.getRole() == UserRole.ADMIN)
                    ? contractRepository.findAll()
                    : contractRepository.findByPartyId(actor.getId());
            if (relatedModule != null && !relatedModule.isBlank()) {
                String mod = relatedModule.trim().toUpperCase();
                list = list.stream()
                        .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().equalsIgnoreCase(mod))
                        .toList();
            }
        }
        return list.stream().map(this::toMap).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getContract(UserAccount actor, Long id) {
        PlatformContract c = contractRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        validationService.requireParticipantOrAdmin(actor, c.getFirstParty().getId(), c.getSecondParty().getId(), "contract");
        return toMap(c);
    }

    @Transactional
    public Map<String, Object> createContract(UserAccount actor, Map<String, Object> body) {
        Long secondPartyId = toLong(body.get("secondPartyId"));
        if (secondPartyId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "secondPartyId is required.");
        }
        UserAccount secondParty = userAccountRepository.findById(secondPartyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Second party user not found."));
        Long firstPartyId = toLong(body.get("firstPartyId"));
        UserAccount firstParty = (actor.getRole() == UserRole.ADMIN && firstPartyId != null)
                ? userAccountRepository.findById(firstPartyId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "First party user not found."))
                : actor;

        String module = reqStr(body.get("relatedModule"), "relatedModule").trim().toUpperCase();
        Long recordId = toLong(body.get("relatedRecordId"));
        if (recordId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "relatedRecordId is required.");

        PlatformContract c = new PlatformContract();
        c.setContractNumber("CTR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        c.setContractType(reqStr(body.get("contractType"), "contractType").trim().toUpperCase());
        c.setRelatedModule(module);
        c.setRelatedRecordId(recordId);
        c.setFirstParty(firstParty);
        c.setSecondParty(secondParty);
        c.setServiceDetails(reqStr(body.get("serviceDetails"), "serviceDetails").trim());
        c.setAgreedAmount(toDecimal(body.get("agreedAmount"), BigDecimal.ZERO));
        if (body.get("startDate") != null && !String.valueOf(body.get("startDate")).isBlank()) {
            c.setStartDate(LocalDate.parse(String.valueOf(body.get("startDate")).trim()));
        }
        if (body.get("endDate") != null && !String.valueOf(body.get("endDate")).isBlank()) {
            c.setEndDate(LocalDate.parse(String.valueOf(body.get("endDate")).trim()));
        }
        c.setTermsAndConditions(body.get("termsAndConditions") == null ? null : String.valueOf(body.get("termsAndConditions")));
        String initialStatus = body.get("contractStatus") != null && !String.valueOf(body.get("contractStatus")).isBlank()
                ? String.valueOf(body.get("contractStatus")).trim().toUpperCase() : "DRAFT";
        if (!"DRAFT".equals(initialStatus) && !"SENT".equals(initialStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Initial contract status must be DRAFT or SENT.");
        }
        c.setContractStatus(initialStatus);
        c.setAcceptedByFirstParty("SENT".equals(initialStatus));
        c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        PlatformContract saved = contractRepository.save(c);

        auditLogService.record(actor, "CONTRACT_CREATED", module, saved.getId(), null, saved.getContractStatus(),
                "Created contract " + saved.getContractNumber() + " for " + module + " #" + recordId);
        notificationRepository.save(new VendorNotification(secondParty,
                "New Contract (" + saved.getContractNumber() + ")",
                firstParty.getFullName() + " created a contract for " + saved.getServiceDetails() + ".",
                "CONTRACT_CREATED", saved.getId()));
        return toMap(saved);
    }

    @Transactional
    public Map<String, Object> updateStatus(UserAccount actor, Long id, String nextStatusRaw) {
        PlatformContract c = contractRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        validationService.requireParticipantOrAdmin(actor, c.getFirstParty().getId(), c.getSecondParty().getId(), "contract");

        String prev = c.getContractStatus();
        String next = validationService.validateTransition("CONTRACT", prev, nextStatusRaw);

        if ("ACCEPTED".equals(next)) {
            if (actor.getId().equals(c.getFirstParty().getId())) c.setAcceptedByFirstParty(true);
            if (actor.getId().equals(c.getSecondParty().getId())) c.setAcceptedBySecondParty(true);
            c.setAcceptedAt(LocalDateTime.now());
        }
        c.setContractStatus(next);
        c.setUpdatedAt(LocalDateTime.now());
        PlatformContract saved = contractRepository.save(c);

        auditLogService.record(actor, "CONTRACT_STATUS_UPDATED", c.getRelatedModule(), c.getId(), prev, next,
                "Contract " + c.getContractNumber() + " moved from " + prev + " to " + next);
        UserAccount other = actor.getId().equals(c.getFirstParty().getId()) ? c.getSecondParty() : c.getFirstParty();
        notificationRepository.save(new VendorNotification(other,
                "Contract " + next + " (" + c.getContractNumber() + ")",
                "Contract " + c.getContractNumber() + " status updated to " + next + ".",
                "CONTRACT_" + next, c.getId()));
        return toMap(saved);
    }

    private Map<String, Object> toMap(PlatformContract c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("contractNumber", c.getContractNumber());
        m.put("contractType", c.getContractType());
        m.put("relatedModule", c.getRelatedModule());
        m.put("relatedRecordId", c.getRelatedRecordId());
        m.put("firstPartyId", c.getFirstParty().getId());
        m.put("firstPartyName", c.getFirstParty().getFullName());
        m.put("firstPartyEmail", c.getFirstParty().getEmail() == null ? "" : c.getFirstParty().getEmail());
        m.put("firstPartyRole", c.getFirstParty().getRole() == null ? "" : c.getFirstParty().getRole().name());
        String fpLogo = resolveFirstPartyLogo(c);
        m.put("firstPartyLogoUrl", fpLogo);
        m.put("companyLogoPath", fpLogo);
        m.put("secondPartyId", c.getSecondParty().getId());
        m.put("secondPartyName", c.getSecondParty().getFullName());
        m.put("secondPartyEmail", c.getSecondParty().getEmail() == null ? "" : c.getSecondParty().getEmail());
        m.put("secondPartyRole", c.getSecondParty().getRole() == null ? "" : c.getSecondParty().getRole().name());
        m.put("serviceDetails", c.getServiceDetails());
        m.put("agreedAmount", c.getAgreedAmount());
        m.put("startDate", c.getStartDate() == null ? null : c.getStartDate().toString());
        m.put("endDate", c.getEndDate() == null ? null : c.getEndDate().toString());
        m.put("termsAndConditions", c.getTermsAndConditions());
        m.put("contractStatus", c.getContractStatus());
        m.put("acceptedByFirstParty", c.isAcceptedByFirstParty());
        m.put("acceptedBySecondParty", c.isAcceptedBySecondParty());
        m.put("acceptedAt", c.getAcceptedAt() == null ? null : c.getAcceptedAt().toString());
        m.put("createdAt", c.getCreatedAt() == null ? "" : c.getCreatedAt().toString());
        m.put("updatedAt", c.getUpdatedAt() == null ? "" : c.getUpdatedAt().toString());
        return m;
    }

    private String resolveFirstPartyLogo(PlatformContract c) {
        UserAccount fp = c.getFirstParty();
        if (fp == null) return "";
        String email = fp.getEmail() != null ? fp.getEmail().trim() : "";
        String mod = c.getRelatedModule() != null ? c.getRelatedModule().trim().toUpperCase(java.util.Locale.ROOT) : "";
        if (!email.isEmpty()) {
            if (mod.startsWith("BRAND") && brandProfileRepository != null) {
                String logo = brandProfileRepository.findByAccountEmailIgnoreCase(email)
                        .map(b -> b.getLogoUrl() != null ? b.getLogoUrl().trim() : "")
                        .orElse("");
                if (!logo.isEmpty()) return logo;
            } else if (!mod.startsWith("EVENT") && castingCompanyRepository != null) {
                String logo = castingCompanyRepository.findByCompanyEmailIgnoreCase(email)
                        .map(co -> co.getCompanyLogoPath() != null ? co.getCompanyLogoPath().trim() : "")
                        .orElse("");
                if (!logo.isEmpty()) return logo;
            }
        }
        return PortalBridgeService.buildPhotoUrl(fp.getProfilePhotoFileName());
    }

    private static String reqStr(Object o, String field) {
        if (o == null || String.valueOf(o).isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        return String.valueOf(o);
    }
    private static Long toLong(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : Long.parseLong(String.valueOf(o).trim()); }
    private static BigDecimal toDecimal(Object o, BigDecimal def) { return (o == null || String.valueOf(o).isBlank()) ? def : new BigDecimal(String.valueOf(o).trim()); }
}
