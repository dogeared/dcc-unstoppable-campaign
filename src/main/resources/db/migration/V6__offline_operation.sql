-- Idempotency log for offline edits. The client generates the operation id
-- before it goes offline; replaying the same queue after a failed response must
-- not apply the edit twice.

create table offline_operation (
    id uuid primary key,
    campaign_id uuid not null references campaign (id) on delete cascade,
    subject varchar(128) not null,
    operation_type varchar(40) not null,
    applied_at timestamptz not null
);

create index idx_offline_operation_campaign on offline_operation (campaign_id);
