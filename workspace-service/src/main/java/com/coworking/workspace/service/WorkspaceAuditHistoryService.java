package com.coworking.workspace.service;

import com.coworking.common.audit.AuditHistoryEntry;
import com.coworking.common.audit.AuditRevisionEntity;
import com.coworking.workspace.ResourceNotFoundException;
import com.coworking.workspace.entity.Workspace;
import com.coworking.workspace.entity.WorkspaceImport;
import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class WorkspaceAuditHistoryService {

    private final EntityManager entityManager;

    public WorkspaceAuditHistoryService(EntityManager entityManager) { this.entityManager = entityManager; }

    @Transactional(readOnly = true)
    public List<AuditHistoryEntry> history(String entityType, Long id) {
        Class<?> entityClass = switch (entityType.toLowerCase()) {
            case "workspace" -> Workspace.class;
            case "workspace-import" -> WorkspaceImport.class;
            default -> throw new IllegalArgumentException("Entity type must be workspace or workspace-import");
        };
        AuditReader reader = AuditReaderFactory.get(entityManager);
        List<?> revisions = reader.createQuery().forRevisionsOfEntity(entityClass, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc()).getResultList();
        if (revisions.isEmpty()) {
            throw new ResourceNotFoundException("Audit history not found for " + entityType + " id " + id);
        }
        return revisions.stream().map(row -> {
            Object[] values = (Object[]) row;
            AuditRevisionEntity revision = (AuditRevisionEntity) values[1];
            return new AuditHistoryEntry(revision.getId(), Instant.ofEpochMilli(revision.getTimestamp()),
                    revision.getUsername(), ((RevisionType) values[2]).name(), values[0]);
        }).toList();
    }
}
