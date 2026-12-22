# 1. The database enforces the money rules

**Chosen:** PostgreSQL constraints stop an invoice from being overpaid, a payment from being used twice, and one business from linking to another's records. The application checks these rules too, so it can give a clear message.

**Rejected:** checking only in Java. One missed check, or two requests at the same moment, could save wrong totals.

**Cost:** some rules exist in two places, and changing one needs a migration.

**Money is stored in sen as whole numbers.** RM12.50 is 1250. Floating-point numbers cannot hold every decimal exactly, so repeated sums drift.

**The application uses a limited database user.** It can add to the history but cannot change or delete it. The owner account is used only for migrations.
