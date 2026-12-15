-- Phase 2 baseline migration: ensure required PostgreSQL extensions exist on Neon.
CREATE EXTENSION IF NOT EXISTS pgcrypto;
