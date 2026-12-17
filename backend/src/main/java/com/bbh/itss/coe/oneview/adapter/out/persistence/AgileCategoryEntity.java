package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_CATEGORY")
@NoArgsConstructor(access = PROTECTED)
public class AgileCategoryEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private String code;
    private String name;
    private String description;
    private int position;
    private boolean active;

    static AgileCategoryEntity create() {
        return new AgileCategoryEntity();
    }

    AgileCategory toDomain() {
        return new AgileCategory(id, code, name, description, position, active, version());
    }

    void apply(AgileCategory category) {
        code = category.code();
        name = category.name();
        description = category.description();
        position = category.position();
        active = category.active();
    }
}
