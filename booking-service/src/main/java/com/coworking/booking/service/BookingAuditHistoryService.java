package com.coworking.booking.service;

import com.coworking.booking.ResourceNotFoundException;
import com.coworking.booking.entity.Booking;
import com.coworking.common.audit.AuditHistoryEntry;
import com.coworking.common.audit.AuditRevisionEntity;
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
public class BookingAuditHistoryService {

    private final EntityManager entityManager;

    public BookingAuditHistoryService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<AuditHistoryEntry> history(Long bookingId) {
        AuditReader reader = AuditReaderFactory.get(entityManager);
        List<?> revisions = reader.createQuery()
                .forRevisionsOfEntity(Booking.class, false, true)
                .add(AuditEntity.id().eq(bookingId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();
        if (revisions.isEmpty()) {
            throw new ResourceNotFoundException("Booking audit history not found: " + bookingId);
        }
        return revisions.stream().map(row -> {
            Object[] values = (Object[]) row;
            Booking booking = (Booking) values[0];
            AuditRevisionEntity revision = (AuditRevisionEntity) values[1];
            RevisionType type = (RevisionType) values[2];
            return new AuditHistoryEntry(revision.getId(), Instant.ofEpochMilli(revision.getTimestamp()),
                    revision.getUsername(), type.name(), booking);
        }).toList();
    }
}
