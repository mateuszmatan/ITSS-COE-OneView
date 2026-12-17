package com.bbh.itss.coe.oneview.domain.catalog;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.trim;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record ProductDetails(String code, String name, String description, String ownerTeam, String contactEmail,
                             Long departmentId, String apolloId) {

    public static final String CODE_PATTERN = "^[A-Z][A-Z0-9_-]{1,49}$";
    public static final String CODE_RULE = "use 2 to 50 upper case letters, digits, '-' or '_', starting with a letter";
    public static final int NAME_MAX = 200;
    public static final int DESCRIPTION_MAX = 4000;
    public static final int OWNER_TEAM_MAX = 200;
    public static final int APOLLO_ID_MAX = 100;
    public static final String APOLLO_ID_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._:-]*$";
    public static final String APOLLO_ID_RULE = "use letters, digits, '.', '_', ':' or '-', starting with a letter or"
            + " a digit";

    public ProductDetails {
        code = trim(code);
        name = trim(name);
        description = trimToNull(description);
        ownerTeam = trimToNull(ownerTeam);
        contactEmail = trimToNull(contactEmail);
        apolloId = trimToNull(apolloId);
    }

    public ValidationProblems validate(ValidationProblems problems, ProductDirectory directory) {
        if (isBlank(code)) {
            problems.add("code", "must not be blank");
        }
        if (isBlank(name)) {
            problems.add("name", "must not be blank");
        }
        problems.fits("name", name, NAME_MAX)
                .fits("description", description, DESCRIPTION_MAX)
                .fits("ownerTeam", ownerTeam, OWNER_TEAM_MAX);
        validateApolloId(problems);
        if (departmentId == null) {
            problems.add("departmentId", "choose the product's business service");
        } else if (!directory.departmentExists(departmentId)) {
            problems.add("departmentId", "business service " + departmentId + " does not exist");
        }
        return problems;
    }

    public void requireUnique(Long productId, ProductDirectory directory) {
        directory.findProductByCode(code)
                .filter(other -> !other.isProduct(productId))
                .ifPresent(other -> {
                    throw new IllegalStateException("Product code " + code + " is already used by " + other.name());
                });
        directory.findProductByName(name)
                .filter(other -> !other.isProduct(productId))
                .ifPresent(other -> {
                    throw new IllegalStateException("A product named " + other.name() + " already exists");
                });
        requireUniqueApolloId(productId, directory);
    }

    ProductDetails withApolloId(String changed) {
        return new ProductDetails(code, name, description, ownerTeam, contactEmail, departmentId, changed);
    }

    ValidationProblems validateApolloId(ValidationProblems problems) {
        problems.fits("apolloId", apolloId, APOLLO_ID_MAX);
        if (apolloId != null && !apolloId.matches(APOLLO_ID_PATTERN)) {
            problems.add("apolloId", APOLLO_ID_RULE);
        }
        return problems;
    }

    void requireUniqueApolloId(Long productId, ProductDirectory directory) {
        if (apolloId != null) {
            directory.findProductByApolloId(apolloId)
                    .filter(other -> !other.isProduct(productId))
                    .ifPresent(other -> {
                        throw new IllegalStateException("Apollo ID " + apolloId + " is already used by "
                                + other.name());
                    });
        }
    }
}
