import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import {
  generateUsers,
  generateReviews,
  generateMessages,
  ADMIN_PASSWORD,
  PATRON_PASSWORD,
} from "./lib/interactions-generators.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const CATALOG_FILE = path.resolve(
  __dirname,
  "../spring-boot-library/src/main/resources/seed/demo-catalog.json"
);
const OUTPUT_FILE = path.resolve(
  __dirname,
  "../spring-boot-library/src/main/resources/seed/demo-interactions.json"
);

async function main() {
  const catalogRaw = await fs.readFile(CATALOG_FILE, "utf-8");
  const catalog = JSON.parse(catalogRaw);
  const books = catalog.books || [];

  const users = generateUsers(9);
  const reviews = generateReviews(users, books);
  const messages = generateMessages(users);

  const payload = {
    generatedAt: new Date().toISOString(),
    credentialsGuide: {
      admin: { email: "admin@example.com", password: ADMIN_PASSWORD },
      primaryPatron: { email: "alex@demo.com", password: PATRON_PASSWORD },
      overduePatron: { email: "sarah@demo.com", password: PATRON_PASSWORD },
    },
    summary: {
      totalUsers: users.length,
      totalReviews: reviews.length,
      totalMessages: messages.length,
    },
    users,
    reviews,
    messages,
  };

  await fs.writeFile(OUTPUT_FILE, JSON.stringify(payload, null, 2), "utf-8");
  console.log(`\nDemo interactions written to: ${OUTPUT_FILE}`);
  console.log(`Users: ${users.length} | Reviews: ${reviews.length} | Messages: ${messages.length}`);
}

main().catch((err) => {
  console.error("Failed to generate interactions:", err);
  process.exit(1);
});
