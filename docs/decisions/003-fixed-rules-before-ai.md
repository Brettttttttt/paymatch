# 3. Fixed rules suggest matches, and a person decides

**Chosen:** four rules, tried in order. Each suggestion says which rule produced it and why.

**Rejected for now:** AI suggestions. There is nothing to measure them against yet. The matches people approve in version 1 become the test data for judging AI later.

**The rules are plain Java with no database.** They take invoices and payments and return suggestions, so their tests run in under a second.

**Invoice numbers match as whole words.** `INV-1` is not found in `INV-10`. Case and punctuation are ignored, because banks often change both.

**Too many equal amounts means no suggestion.** If more than 10 invoices fit on amount alone, a list of them does not help anyone, so the payment is left for a manual match.

**Finding matches twice changes nothing.** Suggestions that are still right keep their IDs. Only outdated ones are replaced, so a person who is reviewing does not lose their place.

**Speed:** amounts and words are looked up in maps, instead of comparing every payment with every invoice. The largest allowed import, 10,000 payments against 10,000 invoices, takes about 5 seconds on a laptop.
