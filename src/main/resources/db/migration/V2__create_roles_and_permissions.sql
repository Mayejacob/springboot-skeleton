CREATE TABLE roles(id uuid PRIMARY KEY, name varchar(64) NOT NULL UNIQUE);
CREATE TABLE permissions(id uuid PRIMARY KEY, name varchar(80) NOT NULL UNIQUE);
