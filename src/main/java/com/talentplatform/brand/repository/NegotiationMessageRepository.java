package com.talentplatform.brand.repository;

import com.talentplatform.brand.model.NegotiationMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NegotiationMessageRepository extends JpaRepository<NegotiationMessage, Long> {
    List<NegotiationMessage> findByApplicationIdOrderByCreatedAtAsc(Long applicationId);
}
