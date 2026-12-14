// Renders a Fountain screenplay to a letter-size PDF in standard screenplay layout
// (Courier Prime 12pt, numbered scenes, page numbers from page 2).
// Usage: node scripts/screenplays/render.mjs <in.fountain> <out.pdf>
// Needs Playwright with Chromium, and network access for the Courier Prime web font.
import { readFileSync, writeFileSync, mkdtempSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const { chromium } = require("playwright");

const [input, output] = process.argv.slice(2);
if (!input || !output) {
  console.error("Usage: node scripts/screenplays/render.mjs <in.fountain> <out.pdf>");
  process.exit(1);
}

const esc = (s) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const src = readFileSync(input, "utf8").replace(/\r\n/g, "\n");

// Title page: "Key: value" lines (with indented continuation lines) before the first blank line.
let body = src;
const title = {};
if (/^Title:/.test(src)) {
  const end = src.indexOf("\n\n");
  const head = src.slice(0, end);
  body = src.slice(end + 2);
  let key = null;
  for (const line of head.split("\n")) {
    const m = line.match(/^(\w[\w ]*):\s*(.*)$/);
    if (m && !line.startsWith(" ")) {
      key = m[1].toLowerCase();
      title[key] = m[2] ? [m[2]] : [];
    } else if (key) title[key].push(line.trim());
  }
}

const isScene = (l) => /^(INT|EXT|EST|INT\.\/EXT|I\/E)[. ]/i.test(l) || (l.startsWith(".") && !l.startsWith(".."));
const isCue = (l) => l === l.toUpperCase() && /[A-Z]/.test(l) && !isScene(l);

let scene = 0;
const html = [];
for (const block of body.split(/\n{2,}/)) {
  const lines = block.split("\n").filter((l) => l.trim() !== "");
  if (!lines.length) continue;
  const first = lines[0].trim();
  if (lines.length === 1 && isScene(first)) {
    scene += 1;
    const text = first.startsWith(".") ? first.slice(1) : first;
    html.push(`<div class="scene"><span class="num l">${scene}</span>${esc(text)}<span class="num r">${scene}</span></div>`);
  } else if (lines.length > 1 && isCue(first)) {
    const parts = [`<div class="cue">${esc(first)}</div>`];
    for (const l of lines.slice(1)) {
      const t = l.trim();
      parts.push(t.startsWith("(") ? `<div class="paren">${esc(t)}</div>` : `<div class="dialogue">${esc(t)}</div>`);
    }
    html.push(`<div class="speech">${parts.join("")}</div>`);
  } else {
    const text = lines.map((l) => l.trim().replace(/^!/, "")).join("<br>");
    html.push(`<div class="action">${esc(text).replace(/&lt;br&gt;/g, "<br>")}</div>`);
  }
}

const css = `
@import url("https://fonts.googleapis.com/css2?family=Courier+Prime:ital,wght@0,400;0,700;1,400&display=block");
@page { size: letter; margin: 1in 0.4in 1in 0.75in; }
@page numbered { @top-right { content: counter(page) "."; font: 12pt "Courier Prime", monospace; vertical-align: bottom; padding-bottom: 0.25in; padding-right: 0.6in; } }
@page numbered:first { @top-right { content: none; } }
.numbered { page: numbered; }
body { margin: 0; padding: 0 0.6in 0 0.75in; font: 12pt/1 "Courier Prime", "Courier New", monospace; }
.action, .scene, .speech { margin: 0 0 12pt; }
.scene { position: relative; text-transform: uppercase; break-after: avoid; }
.num { position: absolute; top: 0; }
.num.l { left: -0.75in; }
.num.r { right: -0.6in; }
.speech { break-inside: avoid; }
.cue { margin-left: 2.2in; }
.paren { margin-left: 1.6in; width: 2in; }
.dialogue { margin-left: 1in; width: 3.5in; }
.title { height: 8.9in; position: relative; }
.title .t { text-align: center; padding-top: 3in; }
.title .c { text-align: center; margin-top: 24pt; }
.title .contact { position: absolute; bottom: 0; left: 0; }

`;

async function pdf(page, htmlDoc, path, withNumbers) {
  const cls = withNumbers ? ' class="numbered"' : "";
  await page.setContent(`<!doctype html><html><head><meta charset="utf-8"><style>${css}</style></head><body${cls}>${htmlDoc}</body></html>`);
  await page.evaluate(() => document.fonts.ready);
  await page.pdf({
    path,
    format: "Letter",
    preferCSSPageSize: true,
  });
}

const browser = await chromium.launch();
const page = await browser.newPage();
const dir = mkdtempSync(join(tmpdir(), "screenplay-"));
const scriptPdf = join(dir, "script.pdf");
await pdf(page, html.join("\n"), scriptPdf, true);
if (title.title) {
  const tp =
    `<div class="title"><div class="t">${esc(title.title.join(" "))}</div>` +
    (title.credit ? `<div class="c">${esc(title.credit.join(" "))}</div>` : "") +
    (title.author ? `<div class="c">${esc(title.author.join(" "))}</div>` : "") +
    (title.contact ? `<div class="contact">${title.contact.map(esc).join("<br>")}</div>` : "") +
    `</div>`;
  const titlePdf = join(dir, "title.pdf");
  await pdf(page, tp, titlePdf, false);
  execFileSync("pdfunite", [titlePdf, scriptPdf, output]);
} else {
  writeFileSync(output, readFileSync(scriptPdf));
}
await browser.close();
console.log(`Wrote ${output} (${scene} scenes)`);
