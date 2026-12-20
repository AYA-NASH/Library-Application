const UA = "LibraryDemoCatalogFetcher/2.0 (contact: demo-admin@library.local)";
const JUNK_TITLE = /^(ebooks?|untitled|books?|notes?|documents?)$/i;
const OFF_TOPIC_TITLE =
  /monty python|v\.\s*united states|united states.*v\.|rubik|free download|diplomacy|gazette|northeast coast|subsistence|landscape plants|agriculture|swastika|nostradamus|star trek|zeitmaschine|musical cryptography|intimacy|collected works/i;
const NON_LATIN_TITLE = /[\u3000-\u9fff\uac00-\ud7af\u0e00-\u0e7f\u0400-\u04ff]/;

export function isRelevantTechnicalTitle(title) {
  const t = String(title || "").trim();
  if (t.length < 4) return false;
  if (JUNK_TITLE.test(t)) return false;
  if (OFF_TOPIC_TITLE.test(t)) return false;
  if (NON_LATIN_TITLE.test(t)) return false;
  return true;
}

export const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

export function stripHtml(raw) {
  if (!raw) return "";
  return raw
    .replace(/<br\s*\/?>/gi, "\n")
    .replace(/<\/p>/gi, "\n\n")
    .replace(/<[^>]+>/g, "")
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/\s+/g, " ")
    .trim();
}

export function sanitizeText(text, max = 500) {
  if (!text) return null;
  const cleaned = stripHtml(text);
  if (!cleaned) return null;
  return cleaned.length > max ? cleaned.slice(0, max - 3) + "..." : cleaned;
}

export function slugify(text) {
  return String(text || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 40);
}

export function first(val) {
  return Array.isArray(val) ? val[0] : val;
}

export async function getJson(url, retries = 4) {
  let lastError;
  for (let i = 1; i <= retries; i++) {
    try {
      const res = await fetch(url, { headers: { "User-Agent": UA }, signal: AbortSignal.timeout(30000) });
      if (res.ok) return await res.json();
      lastError = new Error(`HTTP ${res.status} from ${new URL(url).host}`);
      if (res.status !== 429 && res.status < 500) throw lastError;
    } catch (e) {
      lastError = e;
      if (/^HTTP 4/.test(e.message) && !/^HTTP 429/.test(e.message)) throw e;
    }
    await sleep(2000 * i);
  }
  throw lastError;
}

export async function getBuffer(url) {
  const res = await fetch(url, { headers: { "User-Agent": UA }, signal: AbortSignal.timeout(120000) });
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
  return Buffer.from(await res.arrayBuffer());
}

export async function fetchGoogleBooksByCategory(category, maxResults = 25, apiKey = "", customQuery = null) {
  const query = customQuery || `subject:computers "${category}"`;
  let url = `https://www.googleapis.com/books/v1/volumes?q=${encodeURIComponent(
    query
  )}&maxResults=${maxResults}&printType=books&langRestrict=en`;
  if (apiKey) url += `&key=${apiKey}`;

  const data = await getJson(url);
  const items = data.items || [];
  const results = [];

  for (const item of items) {
    const info = item.volumeInfo || {};
    const access = item.accessInfo || {};
    const webReader = access.webReaderLink;
    const thumbnail =
      info.imageLinks?.thumbnail ||
      info.imageLinks?.smallThumbnail ||
      `https://covers.openlibrary.org/b/id/default-M.jpg`;

    if (!info.title || !webReader) continue;
    if (info.language && info.language !== "en") continue;
    if (!isRelevantTechnicalTitle(info.title)) continue;

    results.push({
      title: sanitizeText(info.title, 255),
      author: sanitizeText(info.authors?.[0] || "Unknown", 255),
      description: sanitizeText(info.description, 500) || `Comprehensive guide on ${category}.`,
      categories: [category],
      img: thumbnail.replace(/^http:/, "https:"),
      imagePublicId: null,
      dataSource: "GOOGLE",
      bookUrl: webReader,
      pdfPublicId: null,
      previewUrl: info.previewLink ? info.previewLink.replace(/^http:/, "https:") : webReader,
    });
  }
  return results;
}

export async function candidatesFromArchive(queryOrName) {
  const subjectClause = queryOrName.includes("OR") || queryOrName.includes("AND")
    ? `(${queryOrName})`
    : `(subject:"${queryOrName}" OR title:"${queryOrName}")`;
  const q = `${subjectClause} AND mediatype:texts AND licenseurl:(*creativecommons*) AND language:eng`;
  const url =
    "https://archive.org/advancedsearch.php?" +
    new URLSearchParams([
      ["q", q],
      ["fl[]", "identifier"], ["fl[]", "title"], ["fl[]", "creator"], ["fl[]", "description"],
      ["sort[]", "downloads desc"],
      ["rows", "40"],
      ["output", "json"],
    ]);
  const data = await getJson(url);
  return (data.response?.docs || [])
    .filter((d) => d.title && first(d.creator) && isRelevantTechnicalTitle(first(d.title)))
    .map((d) => ({
      title: String(first(d.title)),
      author: String(first(d.creator)),
      description: stripHtml(first(d.description) || ""),
      ia: [d.identifier],
      coverUrl: `https://archive.org/services/img/${d.identifier}`,
    }));
}

export async function candidatesFromOpenLibrary(name) {
  const url =
    "https://openlibrary.org/search.json?" +
    new URLSearchParams({
      subject: name.toLowerCase(), has_fulltext: "true", public_scan_b: "true", language: "eng",
      sort: "editions", limit: "40", fields: "key,title,author_name,cover_i,ia,first_sentence",
    });
  const data = await getJson(url);
  return (data.docs || [])
    .filter((d) => d.title && d.author_name?.length && d.ia?.length && isRelevantTechnicalTitle(d.title))
    .map((d) => ({
      title: String(d.title),
      author: String(d.author_name[0]),
      description: stripHtml(typeof d.first_sentence === "string" ? d.first_sentence : d.first_sentence?.value || ""),
      ia: d.ia,
      coverUrl: d.cover_i ? `https://covers.openlibrary.org/b/id/${d.cover_i}-L.jpg` : null,
    }));
}

export async function fetchArchiveMetadataAndPdf(identifier) {
  const meta = await getJson(`https://archive.org/metadata/${encodeURIComponent(identifier)}`);
  const files = meta.files || [];
  const pdfCandidates = files
    .filter((f) => f.name && f.name.toLowerCase().endsWith(".pdf") && !f.name.toLowerCase().endsWith("_text.pdf"))
    .map((f) => ({
      name: f.name,
      size: Number(f.size || 0),
      isText: f.format?.toLowerCase().includes("text"),
    }))
    .filter((f) => f.size > 200 * 1024 && f.size <= 10 * 1024 * 1024);

  if (!pdfCandidates.length) return null;
  pdfCandidates.sort((a, b) => (b.isText ? 1 : 0) - (a.isText ? 1 : 0) || a.size - b.size);
  const chosen = pdfCandidates[0];

  return {
    pdfUrl: `https://archive.org/download/${encodeURIComponent(identifier)}/${encodeURIComponent(chosen.name)}`,
    pdfSize: chosen.size,
    title: meta.metadata?.title || null,
    creator: meta.metadata?.creator || null,
    description: stripHtml(meta.metadata?.description || ""),
    identifier,
  };
}

