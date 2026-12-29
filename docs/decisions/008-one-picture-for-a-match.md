# 8. One picture shows how a payment fits

**Chosen:** a payment lies on top of its invoices, drawn to the same scale. A payment that is too small leaves part of the invoice uncovered, and one that is too big sticks out. Approving presses the payment onto the invoice.

**Rejected:** a table with amounts to compare. It holds the same numbers, but every row has to be worked out in your head. The numbers are still written under each picture, for exact checking and for people who cannot see it.

**Each colour has one meaning.** Blue is money received, pink is an invoice, and yellow is money nobody has explained. The strip under the menu uses the same colours, so every decision visibly turns yellow into blue. Blue also marks what can be clicked. No meaning depends on colour alone.

**One payment is open at a time.** The others wait in a list beside it, and the next one opens after each decision. The open payment is part of the address, so a reload keeps it.

**Cost:** two clicks to look at a payment further down the list, and the picture gets hard to read when one payment covers many invoices. The written amounts still work then.

**A bug this found:** a list that was loading for the first time while a change was being saved could keep its old answer. Every change now cancels lists that are still loading before asking for them again. A browser test forces that exact order.
