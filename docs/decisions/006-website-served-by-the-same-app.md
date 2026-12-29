# 6. The website is served by the same app

**Chosen:** React builds plain files, and Spring Boot serves them next to the API. There is one address and one thing to deploy.

**Rejected:** hosting the website separately. The browser would then treat the API as another site, which means extra rules for cookies and cross-site requests, for no benefit at this size.

**Cost:** changing one word on a screen means deploying the whole app.

**The server decides, and the screen only shows.** The website never works out who is owed what. After every decision it reloads all amounts from the server, so an old total never stays visible. This costs a few extra requests.

**Money stays exact in the browser too.** Amounts are whole numbers of sen. Typed amounts are read as text, because `1.15 * 100` is `114.99999999999999` in JavaScript.

**Every match is drawn as two bars on one scale:** the payment above its invoices. Stripes mean money still owed, and an overhang means money left over. The same fact is always written in words, so nobody has to rely on colour.

**The browser tests use the packaged app and a real database.** They follow the demo from start to finish, and check that every screen fits a phone and passes automatic accessibility checks. Those checks find common problems, not all of them.
