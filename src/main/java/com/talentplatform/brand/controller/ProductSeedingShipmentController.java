package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.WorkspaceRole;
import com.talentplatform.brand.service.ProductSeedingShipmentService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ProductSeedingShipmentController {

    private final ProductSeedingShipmentService shipmentService;
    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;

    public ProductSeedingShipmentController(
            ProductSeedingShipmentService shipmentService,
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService
    ) {
        this.shipmentService = shipmentService;
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
    }

    // ==================== BRAND LOGISTICS ENDPOINTS ====================

    @GetMapping("/api/v1/brand/{brandId}/shipments")
    public List<Map<String, Object>> listForBrand(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        accessService.requireAccess(request, brandId);
        return shipmentService.listForBrand(brandId);
    }

    @GetMapping("/api/v1/brand/{brandId}/shipments/creator-address")
    public Map<String, Object> creatorAddressStatus(
            @PathVariable("brandId") Long brandId,
            @RequestParam("talentId") Long talentId,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        return shipmentService.getCreatorShippingStatus(brandId, talentId);
    }

    @PostMapping("/api/v1/brand/{brandId}/shipments")
    public Map<String, Object> createShipment(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER);
        return shipmentService.createShipmentForBrand(brandId, body);
    }

    @PutMapping("/api/v1/brand/{brandId}/shipments/{shipmentId}")
    public Map<String, Object> updateShipment(
            @PathVariable("brandId") Long brandId,
            @PathVariable("shipmentId") Long shipmentId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId, WorkspaceRole.ADMIN, WorkspaceRole.EDITOR, WorkspaceRole.CAMPAIGN_MANAGER);
        return shipmentService.updateTracking(brandId, shipmentId, body);
    }

    // ==================== PROFESSIONAL / CREATOR ENDPOINTS ====================

    @GetMapping("/api/professional/shipments")
    public List<Map<String, Object>> listForProfessional(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return shipmentService.listForProfessional(user);
    }

    @PostMapping("/api/professional/shipments/{shipmentId}/confirm-received")
    public Map<String, Object> confirmReceived(@PathVariable("shipmentId") Long shipmentId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return shipmentService.confirmProductReceived(user, shipmentId);
    }

    @PostMapping("/api/professional/shipments/{shipmentId}/complaint")
    public Map<String, Object> reportComplaint(
            @PathVariable("shipmentId") Long shipmentId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return shipmentService.reportComplaint(user, shipmentId, body);
    }
}
