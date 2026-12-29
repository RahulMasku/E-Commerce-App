CREATE TABLE delivery_zones (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    code VARCHAR(40) NOT NULL UNIQUE,
    country VARCHAR(10) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE serviceable_postal_codes (
    id UUID PRIMARY KEY,
    zone_id UUID NOT NULL REFERENCES delivery_zones(id) ON DELETE CASCADE,
    postal_code VARCHAR(20) NOT NULL,
    country VARCHAR(10) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (country, postal_code)
);

CREATE TABLE delivery_methods (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    display_name VARCHAR(100) NOT NULL,
    estimated_min_days INT NOT NULL CHECK (estimated_min_days >= 0),
    estimated_max_days INT NOT NULL CHECK (estimated_max_days >= estimated_min_days),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE delivery_fee_rules (
    id UUID PRIMARY KEY,
    zone_id UUID NOT NULL REFERENCES delivery_zones(id) ON DELETE CASCADE,
    method_id UUID NOT NULL REFERENCES delivery_methods(id) ON DELETE CASCADE,
    base_fee NUMERIC(12, 2) NOT NULL CHECK (base_fee >= 0),
    free_delivery_threshold NUMERIC(12, 2) CHECK (free_delivery_threshold IS NULL OR free_delivery_threshold >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (zone_id, method_id)
);

CREATE TABLE delivery_quotes (
    id UUID PRIMARY KEY,
    postal_code VARCHAR(20) NOT NULL,
    country VARCHAR(10) NOT NULL,
    delivery_method_code VARCHAR(40),
    order_subtotal NUMERIC(12, 2) NOT NULL,
    delivery_fee NUMERIC(12, 2),
    estimated_min_days INT,
    estimated_max_days INT,
    serviceable BOOLEAN NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_postal_codes_lookup ON serviceable_postal_codes(country, postal_code, active);
CREATE INDEX idx_fee_rules_zone ON delivery_fee_rules(zone_id, active);
