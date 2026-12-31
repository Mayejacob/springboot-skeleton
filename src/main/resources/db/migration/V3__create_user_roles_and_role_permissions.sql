CREATE TABLE user_roles(user_id uuid REFERENCES users, role_id uuid REFERENCES roles, PRIMARY KEY(user_id,role_id));
CREATE INDEX user_role_idx ON user_roles(role_id);
CREATE TABLE role_permissions(role_id uuid REFERENCES roles ON DELETE CASCADE, permission_id uuid REFERENCES permissions, PRIMARY KEY(role_id,permission_id));
ALTER TABLE users ADD COLUMN auth_version bigint NOT NULL DEFAULT 0;
