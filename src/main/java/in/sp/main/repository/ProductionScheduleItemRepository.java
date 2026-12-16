package in.sp.main.repository;

import in.sp.main.entity.ProductionScheduleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductionScheduleItemRepository extends JpaRepository<ProductionScheduleItem, Long> {
    List<ProductionScheduleItem> findByCompanyIdOrderByScheduleDateAscIdDesc(Long companyId);
    List<ProductionScheduleItem> findByProjectIdOrderByScheduleDateAscIdDesc(Long projectId);
    Optional<ProductionScheduleItem> findByIdAndCompanyId(Long id, Long companyId);

    @Query("SELECT DISTINCT s FROM ProductionScheduleItem s JOIN s.assignedArtists a WHERE a.id IN :artistIds")
    List<ProductionScheduleItem> findByAssignedArtistIds(@Param("artistIds") Collection<Long> artistIds);
}
