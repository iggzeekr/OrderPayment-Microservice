-- PostgreSQL Database Initialization Script
-- This script creates separate databases for each microservice

-- Create databases for each service
CREATE DATABASE authdb;
CREATE DATABASE orderdb;
CREATE DATABASE paymentdb;
CREATE DATABASE inventorydb;
CREATE DATABASE sagadb;

-- Grant privileges
GRANT ALL PRIVILEGES ON DATABASE authdb TO postgres;
GRANT ALL PRIVILEGES ON DATABASE orderdb TO postgres;
GRANT ALL PRIVILEGES ON DATABASE paymentdb TO postgres;
GRANT ALL PRIVILEGES ON DATABASE inventorydb TO postgres;
GRANT ALL PRIVILEGES ON DATABASE sagadb TO postgres;
