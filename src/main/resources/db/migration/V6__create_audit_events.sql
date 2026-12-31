CREATE TABLE audit_events(id uuid PRIMARY KEY, actor uuid, action varchar(80) NOT NULL, target uuid, created_at timestamptz DEFAULT now() NOT NULL, request_id varchar(80));
CREATE INDEX audit_created ON audit_events(created_at);
