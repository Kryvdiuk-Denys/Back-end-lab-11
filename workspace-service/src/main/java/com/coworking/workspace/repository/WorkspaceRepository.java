package com.coworking.workspace.repository;

import com.coworking.workspace.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {

    List<Workspace> findAllByOrderByNameAsc();

    Optional<Workspace> findByCode(String code);
}
