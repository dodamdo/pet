-- Run once on a backed-up database before deploying the tenant-aware application.
-- Oracle DDL commits implicitly. Existing records belong to the original business.
ALTER TABLE pet ADD (tenant_id NUMBER(19) DEFAULT 1 NOT NULL);
ALTER TABLE schedule ADD (tenant_id NUMBER(19) DEFAULT 1 NOT NULL);
ALTER TABLE reservation ADD (tenant_id NUMBER(19) DEFAULT 1 NOT NULL);
ALTER TABLE extraowner ADD (tenant_id NUMBER(19) DEFAULT 1 NOT NULL);
ALTER TABLE noshow ADD (tenant_id NUMBER(19) DEFAULT 1 NOT NULL);

CREATE INDEX idx_pet_tenant ON pet (tenant_id);
CREATE INDEX idx_schedule_tenant_date ON schedule (tenant_id, sch_date);
CREATE INDEX idx_reservation_tenant_date ON reservation (tenant_id, reser_date);
CREATE INDEX idx_extraowner_tenant_pet ON extraowner (tenant_id, pet_id);
CREATE INDEX idx_noshow_tenant_pet ON noshow (tenant_id, pet_id);
