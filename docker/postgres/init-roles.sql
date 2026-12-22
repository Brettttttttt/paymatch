-- Local development only. paymatch_app holds the permissions; paymatch_web logs in.
CREATE ROLE paymatch_app NOLOGIN;
CREATE ROLE paymatch_web LOGIN PASSWORD 'local-only' IN ROLE paymatch_app;
