package com.talentplatform.brand.bph.repository;

import com.talentplatform.brand.bph.model.BphMilestone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BphMilestoneRepository extends JpaRepository<BphMilestone, Long> {
    List<BphMilestone> findByRequestIdOrderBySequenceNoAsc(Long requestId);
    List<BphMilestone> findByRequestIdInOrderByRequestIdDescSequenceNoAsc(List<Long> requestIds);
}
