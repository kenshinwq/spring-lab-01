CREATE TABLE IF NOT EXISTS app_user (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(60)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS user_role (
    user_id BIGINT      NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role    VARCHAR(20) NOT NULL,
    PRIMARY KEY (user_id, role)
);

-- Pre-seeded users; passwords are user123 and admin123 stored strictly as BCrypt hashes ($2a$10$...)
INSERT INTO app_user (username, password_hash, enabled) VALUES
    ('user',  '$2a$10$WmXKmWLHe7LO2n/u4IZw4OIZMzIU0/SF07T0VLW4m6cWyISzL9Nh.', TRUE),
    ('admin', '$2a$10$mCNe3SyoziqMg3FbAjNPkevdLGmRnNI7OC.X6k6nk2.l07JKLOxv2', TRUE)
ON CONFLICT (username) DO NOTHING;

INSERT INTO user_role (user_id, role)
SELECT id, 'USER' FROM app_user WHERE username IN ('user', 'admin')
ON CONFLICT DO NOTHING;

INSERT INTO user_role (user_id, role)
SELECT id, 'ADMIN' FROM app_user WHERE username = 'admin'
ON CONFLICT DO NOTHING;
