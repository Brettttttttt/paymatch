-- Local development only. The first two roles hold permissions; the other two log in with them.
CREATE ROLE paymatch_app NOLOGIN;
CREATE ROLE paymatch_cleanup NOLOGIN;
CREATE ROLE paymatch_web LOGIN PASSWORD 'local-only' IN ROLE paymatch_app;
CREATE ROLE paymatch_janitor LOGIN PASSWORD 'local-only' IN ROLE paymatch_cleanup;
