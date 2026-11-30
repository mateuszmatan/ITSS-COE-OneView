--liquibase formatted sql

-- The Apollo ID of a product: the unique ID of the application in Apollo. Optional, so that the products that exist
-- stay as they are; no two products may carry the same one.
--
-- Each changeset holds one statement, because Oracle commits every DDL statement on its own: a statement that fails
-- leaves nothing of its changeset applied, and the next start runs the changeset again.

--changeset oneview:055-product-apollo-id dbms:oracle,h2
ALTER TABLE DSO_PRODUCT ADD APOLLO_ID VARCHAR2(100);
--rollback ALTER TABLE DSO_PRODUCT DROP COLUMN APOLLO_ID;

--changeset oneview:055-product-apollo-id-unique dbms:oracle,h2
ALTER TABLE DSO_PRODUCT ADD CONSTRAINT UK_DSO_PRODUCT_APOLLO_ID UNIQUE (APOLLO_ID);
--rollback ALTER TABLE DSO_PRODUCT DROP CONSTRAINT UK_DSO_PRODUCT_APOLLO_ID;
