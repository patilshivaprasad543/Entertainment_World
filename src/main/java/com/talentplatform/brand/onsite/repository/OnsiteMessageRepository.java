package com.talentplatform.brand.onsite.repository;

import com.talentplatform.brand.onsite.model.OnsiteMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OnsiteMessageRepository extends JpaRepository<OnsiteMessage, Long> {
    List<OnsiteMessage> findByProjectIdOrderByCreatedAtAscIdAsc(Long projectId);
}
