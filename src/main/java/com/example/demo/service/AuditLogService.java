package com.example.demo.service;

import com.example.demo.model.AuditLog;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.AuditLogRepository;
import com.example.demo.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private UserAccountRepository userAccountRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public AuditLog record(
            UserAccount actor,
            String actionType,
            String moduleName,
            Long relatedRecordId,
            String previousStatus,
            String newStatus,
            String description
    ) {
        AuditLog log = new AuditLog();
        log.setUserId(actor != null ? actor.getId() : null);
        log.setUserRole(actor != null && actor.getRole() != null ? actor.getRole().name() : "SYSTEM");
        log.setActionType(actionType);
        log.setModuleName(moduleName);
        log.setRelatedRecordId(relatedRecordId);
        log.setPreviousStatus(previousStatus);
        log.setNewStatus(newStatus);
        log.setActionDescription(description != null && description.length() > 580 ? description.substring(0, 580) : description);
        log.setCreatedAt(LocalDateTime.now());
        return auditLogRepository.save(log);
    }

    public List<Map<String, Object>> listLogs(String moduleName, Long userId) {
        List<AuditLog> logs;
        if (moduleName != null && !moduleName.isBlank()) {
            logs = auditLogRepository.findByModuleNameOrderByCreatedAtDesc(moduleName.trim().toUpperCase());
        } else if (userId != null) {
            logs = auditLogRepository.findByUserIdOrderByCreatedAtDesc(userId);
        } else {
            logs = auditLogRepository.findTop200ByOrderByCreatedAtDesc();
        }
        Map<Long, UserAccount> userMap = new HashMap<>();
        if (userAccountRepository != null && !logs.isEmpty()) {
            Set<Long> ids = logs.stream().map(AuditLog::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!ids.isEmpty()) {
                userAccountRepository.findAllById(ids).forEach(u -> userMap.put(u.getId(), u));
            }
        }
        return logs.stream().map(l -> toMap(l, userMap)).toList();
    }

    private Map<String, Object> toMap(AuditLog l, Map<Long, UserAccount> userMap) {
        UserAccount actor = l.getUserId() != null ? userMap.get(l.getUserId()) : null;
        String actorName = "System";
        String actorEmail = "";
        if (actor != null) {
            String full = actor.getFullName() != null ? actor.getFullName().trim() : "";
            String org = actor.getOrganizationName() != null ? actor.getOrganizationName().trim() : "";
            actorName = !full.isEmpty() ? (!org.isEmpty() ? full + " (" + org + ")" : full) : (!org.isEmpty() ? org : "User #" + actor.getId());
            actorEmail = actor.getEmail() != null ? actor.getEmail() : "";
        } else if (l.getUserId() != null) {
            actorName = "Account #" + l.getUserId();
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", l.getId());
        m.put("userId", l.getUserId());
        m.put("actorName", actorName);
        m.put("actorEmail", actorEmail);
        m.put("userRole", l.getUserRole());
        m.put("actionType", l.getActionType());
        m.put("moduleName", l.getModuleName());
        m.put("relatedRecordId", l.getRelatedRecordId());
        m.put("previousStatus", l.getPreviousStatus());
        m.put("newStatus", l.getNewStatus());
        m.put("actionDescription", l.getActionDescription());
        m.put("timestamp", l.getCreatedAt() == null ? "" : l.getCreatedAt().toString());
        return m;
    }
}
