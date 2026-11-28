package com.coworking.common.audit;

import org.hibernate.envers.RevisionListener;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public class AuditRevisionListener implements RevisionListener {

    @Override
    public void newRevision(Object revisionObject) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = "system";
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getName() != null && !authentication.getName().isBlank()) {
            username = authentication.getName();
        }
        ((AuditRevisionEntity) revisionObject).setUsername(username);
    }
}
