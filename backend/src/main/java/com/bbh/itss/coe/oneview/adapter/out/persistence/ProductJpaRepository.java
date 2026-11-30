package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductJpaRepository extends JpaRepository<ProductEntity, Long> {

    List<ProductEntity> findAllByOrderByNameAsc();

    List<ProductEntity> findByDepartmentIdOrderByNameAsc(Long departmentId);

    Optional<ProductEntity> findByCodeIgnoreCase(String code);

    Optional<ProductEntity> findByNameIgnoreCase(String name);

    Optional<ProductEntity> findByApolloIdIgnoreCase(String apolloId);

    @Query("select p.departmentId, count(p) from ProductEntity p where p.departmentId is not null group by p.departmentId")
    List<Object[]> countByDepartment();
}
