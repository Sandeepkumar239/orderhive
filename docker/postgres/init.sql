-- Creates one database per microservice so each service owns its data store.
-- The default 'orderhive' user (set via POSTGRES_USER) is the owner of all four.

CREATE DATABASE orderhive_orders    OWNER orderhive;
CREATE DATABASE orderhive_payments  OWNER orderhive;
CREATE DATABASE orderhive_inventory OWNER orderhive;
CREATE DATABASE orderhive_shipping  OWNER orderhive;
