package com.example.demo.repository;

import com.example.demo.model.ProductionCoordinationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductionCoordinationRequestRepository extends JpaRepository<ProductionCoordinationRequest, Long> {
    List<ProductionCoordinationRequest> findByCompanyIdOrderByCreatedAtDescIdDesc(Long companyId);
    List<ProductionCoordinationRequest> findByProductionHouseIdOrderByCreatedAtDescIdDesc(Long productionHouseId);
    List<ProductionCoordinationRequest> findByEventManagerIdOrderByCreatedAtDescIdDesc(Long eventManagerUserId);
    List<ProductionCoordinationRequest> findByProjectIdOrderByCreatedAtDescIdDesc(Long projectId);
    List<ProductionCoordinationRequest> findByProductionProjectIdOrderByCreatedAtDescIdDesc(Long productionProjectId);
    Optional<ProductionCoordinationRequest> findByIdAndCompanyId(Long id, Long companyId);
    Optional<ProductionCoordinationRequest> findByIdAndProductionHouseId(Long id, Long productionHouseId);
    Optional<ProductionCoordinationRequest> findByIdAndEventManagerId(Long id, Long eventManagerUserId);
    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);
    long countByProductionHouseIdAndStatusIgnoreCase(Long productionHouseId, String status);
    List<ProductionCoordinationRequest> findByStatusIn(Collection<String> statuses);
    List<ProductionCoordinationRequest> findByHostedEventIdAndStatusIn(Long hostedEventId, Collection<String> statuses);
    List<ProductionCoordinationRequest> findByHostedEventIdInAndStatusIn(Collection<Long> hostedEventIds, Collection<String> statuses);
}
