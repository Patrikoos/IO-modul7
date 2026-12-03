-- ============================================================================
-- EduEvent - Initial Database Schema (PostgreSQL 19)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Moduł 1: Zarządzanie użytkownikami i autoryzacją
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    role          VARCHAR(32)  NOT NULL CHECK (role IN ('ADMIN', 'ORGANIZER', 'PARTICIPANT')),
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_role ON users (role);

-- ----------------------------------------------------------------------------
-- Moduł 2 & Moduł 8: Kategorie wydarzeń
-- ----------------------------------------------------------------------------
CREATE TABLE event_categories (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- ----------------------------------------------------------------------------
-- Moduł 2: Zarządzanie wydarzeniami (centralna tabela systemu)
-- ----------------------------------------------------------------------------
CREATE TABLE events (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title            VARCHAR(255) NOT NULL,
    description      TEXT,
    event_date       DATE         NOT NULL,
    event_time       TIME         NOT NULL,
    duration_minutes INTEGER      NOT NULL DEFAULT 60 CHECK (duration_minutes > 0),
    location         VARCHAR(255) NOT NULL,
    speaker          VARCHAR(255),
    capacity         INTEGER      NOT NULL CHECK (capacity > 0),
    status           VARCHAR(32)  NOT NULL DEFAULT 'DRAFT'
                                  CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    organizer_id     UUID         NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    category_id      UUID         NOT NULL REFERENCES event_categories (id) ON DELETE RESTRICT,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_events_status_date ON events (status, event_date, event_time);
CREATE INDEX idx_events_category_id ON events (category_id);
CREATE INDEX idx_events_organizer_id ON events (organizer_id);

-- ----------------------------------------------------------------------------
-- Moduł 4: Zapisy uczestników i lista rezerwowa
-- ----------------------------------------------------------------------------
CREATE TABLE event_registrations (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id          UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    user_id           UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status            VARCHAR(32) NOT NULL CHECK (status IN ('CONFIRMED', 'WAITLIST', 'CANCELLED')),
    waitlist_position INTEGER     CHECK (waitlist_position IS NULL OR waitlist_position > 0),
    registered_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_event_registrations_event_user UNIQUE (event_id, user_id)
);

CREATE INDEX idx_registrations_event_status ON event_registrations (event_id, status);
CREATE INDEX idx_registrations_user_id ON event_registrations (user_id);

-- ----------------------------------------------------------------------------
-- Moduł 6: Obecność, frekwencja i potwierdzanie udziału
-- ----------------------------------------------------------------------------
CREATE TABLE attendances (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id            UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    participant_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status              VARCHAR(32) NOT NULL DEFAULT 'NIEOZNACZONA'
                                    CHECK (status IN ('NIEOZNACZONA', 'OBECNY', 'NIEOBECNY')),
    confirmation_method VARCHAR(32) CHECK (confirmation_method IN ('MANUAL', 'CODE', 'QR')),
    marked_by           UUID        REFERENCES users (id) ON DELETE SET NULL,
    marked_at           TIMESTAMPTZ,
    CONSTRAINT uq_attendances_event_participant UNIQUE (event_id, participant_id)
);

CREATE INDEX idx_attendances_event_id ON attendances (event_id);
CREATE INDEX idx_attendances_participant_id ON attendances (participant_id);

CREATE TABLE attendances_qr_code(
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id            UUID        NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    token               VARCHAR(100) NOT NULL,
    created_at          TIMESTAMPTZ,
    expires_at          TIMESTAMPTZ,
    CONSTRAINT uq_attendances_qr_code_event_token UNIQUE (event_id, token)
);
CREATE INDEX idx_attendances_qr_code_event_id ON attendances_qr_code (event_id);

-- ----------------------------------------------------------------------------
-- Moduł 7: Powiadomienia i komunikacja z uczestnikami
-- ----------------------------------------------------------------------------
CREATE TABLE notifications (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_id   UUID         REFERENCES events (id) ON DELETE SET NULL,
    type       VARCHAR(64)  NOT NULL CHECK (type IN (
                   'REGISTRATION_CONFIRMED',
                   'WAITLIST_PROMOTED',
                   'EVENT_PUBLISHED',
                   'EVENT_UPDATED',
                   'EVENT_CANCELLED',
                   'EVENT_REMINDER'
               )),
    title      VARCHAR(255) NOT NULL,
    message    TEXT         NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read, created_at DESC);

-- ----------------------------------------------------------------------------
-- Moduł 8: Podstawowe ustawienia systemu (Panel administracyjny)
-- ----------------------------------------------------------------------------
CREATE TABLE system_settings (
    setting_key   VARCHAR(100) PRIMARY KEY,
    setting_value TEXT        NOT NULL,
    description   TEXT,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
