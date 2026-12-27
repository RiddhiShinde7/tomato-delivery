# 5. Never show an AI answer that skipped the data

**Problem.** An AI can sound certain while inventing a delivery time or a refund.

**Decision.** The AI can only learn about an order by calling our tools. If it answers without a successful lookup, or
fails, or is cut off, the customer gets a template built from the same facts. Status and delay reason in the response
always come from the database.

**Why are delay reasons plain rules?** The same order must always get the same reason, for customers and operations
alike, and we must be able to explain it.

**What we give up.** The AI can still word a true fact badly. The tools therefore explain each status in a sentence.
Answers take a few seconds, because the AI is asked at least twice.
