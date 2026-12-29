# 5. Server sessions, and the workspace comes only from the login

**Chosen:** a normal login session. The browser holds a random ID in a cookie that scripts cannot read, and the server remembers who it belongs to.

**Rejected:** storing a JWT in the browser. A script injected into the page could steal it, and logging out would not really end it. JWTs help when many services must check a login, and PayMatch has one.

**Cost:** sessions are kept in memory, so restarting the server logs everyone out. That is fine for one server. Several servers would need shared sessions.

**Isolation has three layers:**

1. The workspace ID always comes from the session. No endpoint accepts one.
2. Every query filters by workspace, so another business's record gives the same "not found" as a missing one.
3. Foreign keys include the workspace, so the database refuses a link between two businesses even if the code is wrong.

**Two tests find the endpoints by themselves.** One checks that every endpoint needs a login. The other checks that every endpoint with an ID refuses another business. A new endpoint cannot be forgotten.

**CSRF protection:** another website can make a browser send its PayMatch cookie, but it cannot read the token that PayMatch expects in a header.

**Demo cleanup has its own database user.** It cannot read or change any table. It can only call one function, which deletes expired demos and nothing else.

**Known limit:** attempts are counted in memory, by network address. People who share an address also share the demo limit.
