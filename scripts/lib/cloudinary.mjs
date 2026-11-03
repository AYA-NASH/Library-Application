import fs from "node:fs/promises";
import crypto from "node:crypto";

export async function loadCloudinaryConfig(envFile, dryRun = false) {
  const env = { ...process.env };
  try {
    const raw = await fs.readFile(envFile, "utf-8");
    for (const line of raw.split(/\r?\n/)) {
      const m = line.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*)\s*$/);
      if (m && !(m[1] in process.env)) env[m[1]] = m[2].replace(/^["']|["']$/g, "");
    }
  } catch {
    // .env is optional if values exist in environment
  }

  const googleApiKey = env.GOOGLE_BOOKS_API_KEY || "";
  const cfg = {
    cloudName: env.CLOUDINARY_CLOUD_NAME,
    apiKey: env.CLOUDINARY_API_KEY,
    apiSecret: env.CLOUDINARY_API_SECRET,
    googleApiKey,
  };

  if (!cfg.cloudName || !cfg.apiKey || !cfg.apiSecret) {
    if (dryRun) return cfg;
    throw new Error("Missing CLOUDINARY_* credentials in spring-boot-library/.env");
  }
  return cfg;
}

export async function uploadToCloudinary(cfg, { buffer, resourceType, folder, publicId, mime }) {
  const params = { folder, overwrite: "true", public_id: publicId, timestamp: String(Math.floor(Date.now() / 1000)) };
  const toSign = Object.keys(params).sort().map((k) => `${k}=${params[k]}`).join("&");
  const signature = crypto.createHash("sha1").update(toSign + cfg.apiSecret).digest("hex");

  const form = new FormData();
  Object.entries(params).forEach(([k, v]) => form.append(k, v));
  form.append("api_key", cfg.apiKey);
  form.append("signature", signature);
  form.append("file", new Blob([buffer], { type: mime }), publicId);

  const res = await fetch(`https://api.cloudinary.com/v1_1/${cfg.cloudName}/${resourceType}/upload`, {
    method: "POST",
    body: form,
    signal: AbortSignal.timeout(180000),
  });
  const json = await res.json();
  if (!res.ok) throw new Error(json?.error?.message || `Cloudinary HTTP ${res.status}`);
  return { url: json.secure_url, publicId: json.public_id };
}

