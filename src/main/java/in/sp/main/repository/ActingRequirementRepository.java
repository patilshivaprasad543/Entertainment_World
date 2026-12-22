package in.sp.main.repository;

import in.sp.main.entity.ActingRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ActingRequirementRepository extends JpaRepository<ActingRequirement, Long> {
    List<ActingRequirement> findByCompanyIdOrderByIdDesc(Long companyId);
    List<ActingRequirement> findByProjectIdOrderByIdDesc(Long projectId);
    List<ActingRequirement> findByStatusIgnoreCaseOrderByIdDesc(String status);
    Optional<ActingRequirement> findByIdAndCompanyId(Long id, Long companyId);
    long countByCompanyIdAndStatusIgnoreCase(Long companyId, String status);
    Optional<ActingRequirement> findFirstBySourceCharacterIdAndProjectId(Long sourceCharacterId, Long projectId);
    List<ActingRequirement> findByProjectIdOrderByIdAsc(Long projectId);
}
