import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { loadCloudinaryConfig, uploadToCloudinary } from "./lib/cloudinary.mjs";
import {
  fetchGoogleBooksByCategory,
  candidatesFromArchive,
  candidatesFromOpenLibrary,
  fetchArchiveMetadataAndPdf,
  getBuffer,
  sanitizeText,
  slugify,
  sleep,
} from "./lib/book-providers.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ENV_FILE = path.resolve(__dirname, "../spring-boot-library/.env");
const OUTPUT_FILE = path.resolve(
  __dirname,
  "../spring-boot-library/src/main/resources/seed/demo-catalog.json"
);

const CATEGORIES = [
  {
    name: "Java",
    archiveQuery: '("java programming" OR "spring boot" OR "java notes")',
    googleQuery: 'subject:computers "java programming" OR "spring boot"',
    targetInternal: 4,
    targetGoogle: 6,
  },
  {
    name: "JavaScript & Web",
    archiveQuery: '("javascript" OR "typescript" OR "node.js") AND ("programming" OR "web")',
    googleQuery: 'subject:computers "javascript" OR "typescript" OR "react"',
    targetInternal: 4,
    targetGoogle: 6,
  },
  {
    name: "Python",
    archiveQuery: '("python programming" OR "python notes" OR "intermediate python")',
    googleQuery: 'subject:computers "python programming" -monty',
    targetInternal: 4,
    targetGoogle: 6,
  },
  {
    name: "DevOps & Cloud",
    archiveQuery: '("docker" OR "kubernetes" OR "devops" OR "linux administration")',
    googleQuery: 'subject:computers "docker" OR "kubernetes" OR "devops" OR "cloud architecture"',
    targetInternal: 3,
    targetGoogle: 5,
  },
  {
    name: "Databases",
    archiveQuery: '("database systems" OR "sql" OR "postgresql" OR "relational database")',
    googleQuery: 'subject:computers "database systems" OR "sql" OR "data modeling"',
    targetInternal: 3,
    targetGoogle: 5,
  },
  {
    name: "Algorithms & Data Structures",
    archiveQuery: '("algorithms" AND ("data structures" OR "computational" OR "computer science"))',
    googleQuery: 'subject:computers "algorithm design" OR "data structures"',
    targetInternal: 3,
    targetGoogle: 5,
  },
  {
    name: "AI & Machine Learning",
    archiveQuery: '("machine learning" OR "deep learning" OR "neural networks") AND ("computer" OR "language models")',
    googleQuery: 'subject:computers "machine learning" OR "deep learning"',
    targetInternal: 3,
    targetGoogle: 5,
  },
  {
    name: "Security & Cryptography",
    archiveQuery: '("cryptography" OR "ciphers" OR "network security" OR "cybersecurity")',
    googleQuery: 'subject:computers "cryptography" OR "application security"',
    targetInternal: 3,
    targetGoogle: 5,
  },
];

function mulberry32(a) {
  return function () {
    let t = (a += 0x6d2b79f5);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(42);
const randomCopies = () => 2 + Math.floor(rand() * 7);

async function findPdfForCandidate(candidate) {
  for (const id of candidate.ia || []) {
    try {
      const match = await fetchArchiveMetadataAndPdf(id);
      if (match) return match;
    } catch {
      // Continue to next identifier
    }
  }
  return null;
}

async function harvestInternalBooks(cat, cloudinaryCfg, existingTitles) {
  const harvested = [];
  const archiveCandidates = await candidatesFromArchive(cat.archiveQuery || cat.name).catch(() => []);
  const olCandidates = await candidatesFromOpenLibrary(cat.name).catch(() => []);
  const pool = [...archiveCandidates, ...olCandidates];

  for (const cand of pool) {
    if (harvested.length >= cat.targetInternal) break;
    const title = sanitizeText(cand.title, 255);
    const key = title.toLowerCase();
    if (existingTitles.has(key)) continue;

    const match = await findPdfForCandidate(cand);
    if (!match) continue;

    try {
      const slug = slugify(title);
      const pdfBuf = await getBuffer(match.pdfUrl);
      const pdfUp = await uploadToCloudinary(cloudinaryCfg, {
        buffer: pdfBuf,
        resourceType: "raw",
        folder: "library-books",
        publicId: `${slug}.pdf`,
        mime: "application/pdf",
      });

      let imgUrl = cand.coverUrl;
      let imgPublicId = null;
      if (imgUrl) {
        try {
          const imgBuf = await getBuffer(imgUrl);
          const imgUp = await uploadToCloudinary(cloudinaryCfg, {
            buffer: imgBuf,
            resourceType: "image",
            folder: "library-books-covers",
            publicId: `${slug}_cover`,
            mime: "image/jpeg",
          });
          imgUrl = imgUp.url;
          imgPublicId = imgUp.publicId;
        } catch {
          // Keep fallback cover URL
        }
      }

      const copies = randomCopies();
      harvested.push({
        title,
        author: sanitizeText(match.creator || cand.author || "Unknown Author", 255),
        description: sanitizeText(match.description || cand.description, 500) || `Classic reference work on ${cat.name}.`,
        copies,
        copiesAvailable: copies,
        categories: [cat.name],
        img: imgUrl,
        imagePublicId: imgPublicId,
        dataSource: "INTERNAL",
        bookUrl: pdfUp.url,
        pdfPublicId: pdfUp.publicId,
        previewUrl: pdfUp.url,
      });

      existingTitles.add(key);
      await sleep(1500);
    } catch (err) {
      console.warn(`[Skip] "${title}": ${err.message}`);
    }
  }
  return harvested;
}

async function harvestGoogleBooks(cat, apiKey, existingTitles) {
  const books = await fetchGoogleBooksByCategory(cat.name, 30, apiKey, cat.googleQuery);
  const harvested = [];

  for (const b of books) {
    if (harvested.length >= cat.targetGoogle) break;
    const key = b.title.toLowerCase();
    if (existingTitles.has(key)) continue;

    const copies = randomCopies();
    harvested.push({
      ...b,
      copies,
      copiesAvailable: copies,
    });
    existingTitles.add(key);
  }
  return harvested;
}

async function main() {
  const cloudinaryCfg = await loadCloudinaryConfig(ENV_FILE);
  const existingTitles = new Set();
  const allBooks = [];

  for (const cat of CATEGORIES) {
    console.log(`\n=== Processing Category: ${cat.name} ===`);
    const internalBooks = await harvestInternalBooks(cat, cloudinaryCfg, existingTitles);
    console.log(`  Internal Books: ${internalBooks.length}/${cat.targetInternal}`);

    const googleBooks = await harvestGoogleBooks(cat, cloudinaryCfg.googleApiKey, existingTitles);
    console.log(`  Google Books:   ${googleBooks.length}/${cat.targetGoogle}`);

    allBooks.push(...internalBooks, ...googleBooks);
  }

  const payload = {
    generatedAt: new Date().toISOString(),
    categories: CATEGORIES.map((c) => c.name),
    summary: {
      totalBooks: allBooks.length,
      internalBooks: allBooks.filter((b) => b.dataSource === "INTERNAL").length,
      googleBooks: allBooks.filter((b) => b.dataSource === "GOOGLE").length,
    },
    books: allBooks,
  };

  await fs.mkdir(path.dirname(OUTPUT_FILE), { recursive: true });
  await fs.writeFile(OUTPUT_FILE, JSON.stringify(payload, null, 2), "utf-8");
  console.log(`\nDemo catalog written to: ${OUTPUT_FILE}`);
}

main().catch((err) => {
  console.error("Catalog generation failed:", err);
  process.exit(1);
});
