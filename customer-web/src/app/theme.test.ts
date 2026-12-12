import { globSync, readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import ts from "typescript";
import { describe, expect, it } from "vitest";

const textPairs = [
  ["ink", "paper"],
  ["ink", "surface"],
  ["muted", "paper"],
  ["muted", "surface"],
  ["muted", "soft"],
  ["on-accent", "accent"],
  ["on-accent-muted", "accent"],
  ["accent", "surface"],
  ["accent", "soft"],
  ["ok-ink", "ok-bg"],
  ["warn-ink", "warn-bg"],
  ["neutral-ink", "neutral-bg"],
  ["danger", "surface"],
  ["danger", "danger-bg"],
  ["placeholder-ink", "placeholder-bg"],
] as const;

function relativeLuminance(hex: string) {
  const linearChannel = (offset: number) => {
    const channel = parseInt(hex.slice(offset, offset + 2), 16) / 255;
    return channel <= 0.04045
      ? channel / 12.92
      : ((channel + 0.055) / 1.055) ** 2.4;
  };
  return (
    0.2126 * linearChannel(1) +
    0.7152 * linearChannel(3) +
    0.0722 * linearChannel(5)
  );
}

describe("Tương phản token AresOto", () => {
  const tokens = readFileSync(new URL("./tokens.css", import.meta.url), "utf8");

  function tokenLuminance(name: string) {
    const hex = tokens.match(
      new RegExp(String.raw`--${name}:\s*(#[0-9a-f]{6})\s*;`, "i"),
    )?.[1];
    if (!hex) throw new Error(`Thiếu giá trị màu của token --${name}`);
    return relativeLuminance(hex);
  }

  function contrast(foreground: string, background: string) {
    const first = tokenLuminance(foreground);
    const second = tokenLuminance(background);
    return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
  }

  it.each(textPairs)(
    "chữ %s trên nền %s đạt 4,5:1",
    (foreground, background) => {
      expect(contrast(foreground, background)).toBeGreaterThanOrEqual(4.5);
    },
  );

  it.each(["surface", "paper"])(
    "viền line-strong trên nền %s đạt 3:1",
    (background) => {
      expect(contrast("line-strong", background)).toBeGreaterThanOrEqual(3);
    },
  );
});

const src = new URL("../", import.meta.url);
const defaultTheme = readFileSync(
  new URL(import.meta.resolve("tailwindcss/theme.css")),
  "utf8",
);
const defaultColors = [...defaultTheme.matchAll(/--color-([\w-]+)\s*:/g)].map(
  ([, color]) => color,
);
const colorUtilities = [
  "accent",
  "bg",
  "border(?:-b[es]|-[bestrlxy])?",
  "caret",
  "decoration",
  "divide",
  "drop-shadow",
  "fill",
  "from",
  "inset-ring",
  "inset-shadow",
  "mask-(?:[blrtyx]|linear|radial|conic)-(?:from|to)",
  "outline",
  "placeholder",
  "ring(?:-offset)?",
  "scrollbar-(?:thumb|track)",
  "shadow",
  "stroke",
  "text",
  "text-shadow",
  "to",
  "via",
].join("|");
const tailwindColor = new RegExp(
  String.raw`(?:^|(?<=[\s:.]))!?(?:${colorUtilities})-(?:${defaultColors.join("|")})(?=$|[\s/\\!;:.,)\]{}])`,
  "g",
);
const colorLiteral =
  /(?<![\w/-])#(?:[\da-f]{3,4}|[\da-f]{6}|[\da-f]{8})(?![\w-])|\b(?:rgba?|hsla?)\([^)]*\)/gi;

function colorViolations(relativePath: string, source: string) {
  const path = relativePath.replaceAll("\\", "/");
  if (
    !/\.(?:ts|tsx|css)$/.test(path) ||
    path === "app/tokens.css" ||
    /\.(?:test|spec)\.(?:ts|tsx|css)$/.test(path) ||
    /(?:^|\/)(?:__tests__|tests?)(?:\/|$)/.test(path)
  )
    return [];

  const findings = new Set<string>();
  function check(text: string, pattern: RegExp) {
    for (const [match] of text.matchAll(pattern)) findings.add(match);
  }

  if (path.endsWith(".css")) {
    const css = source.replace(/\/\*[\s\S]*?\*\/|\burl\([^)]*\)/gi, "");
    for (const [, value = ""] of css.matchAll(
      /(?:^|(?<=[{;]))\s*[\w-]+\s*:\s*([^;{}]+)/g,
    )) {
      check(value, colorLiteral);
    }
    check(css, tailwindColor);
  } else {
    const parsed = ts.createSourceFile(
      path,
      source,
      ts.ScriptTarget.ESNext,
      true,
    );
    function visit(node: ts.Node) {
      if (ts.isStringLiteralLike(node) || ts.isTemplateLiteralToken(node)) {
        const text = node.text;
        const parent = ts.isJsxExpression(node.parent)
          ? node.parent.parent
          : node.parent;
        const isLink =
          ts.isJsxAttribute(parent) &&
          /^(?:href|to|src)$/.test(parent.name.getText(parsed));
        if (!isLink && !/^(?:https?:|\/|\.\.?\/)/i.test(text)) {
          check(text, colorLiteral);
          check(text, tailwindColor);
        }
      }
      ts.forEachChild(node, visit);
    }
    visit(parsed);
  }
  return [...findings];
}

describe("Chỉ dùng màu từ token AresOto", () => {
  it("không có mã màu trực tiếp hoặc tiện ích màu Tailwind mặc định trong src", () => {
    const violations = globSync("**/*.{ts,tsx,css}", {
      cwd: fileURLToPath(src),
    })
      .sort()
      .flatMap((path) =>
        colorViolations(path, readFileSync(new URL(path, src), "utf8")).map(
          (match) => `${path}: ${match}`,
        ),
      );
    expect(violations).toEqual([]);
  });

  it("phát hiện cả mã màu và tiện ích màu mặc định, kể cả khi có biến thể", () => {
    expect(
      colorViolations(
        "view.tsx",
        '<div style={{ color: "#fff" }} className="bg-white hover:border-gray-500/60 [color:#eee]" />',
      ),
    ).toEqual(["#fff", "#eee", "bg-white", "border-gray-500"]);
    expect(
      colorViolations(
        "view.ts",
        "export const theme = `bg-gray-100 text-white border-bs-black mask-x-from-gray-500`;",
      ),
    ).toEqual([
      "bg-gray-100",
      "text-white",
      "border-bs-black",
      "mask-x-from-gray-500",
    ]);
    expect(
      colorViolations(
        "view.css",
        ".sample { @apply from-red-600; color: hsl(0 0% 0%); background: rgba(1, 2, 3, 0.5); }",
      ),
    ).toEqual(["hsl(0 0% 0%)", "rgba(1, 2, 3, 0.5)", "from-red-600"]);
  });

  it("bỏ qua tệp token, ảnh SVG và mã màu trong test", () => {
    expect(
      colorViolations("app/tokens.css", ":root { --surface: #fff; }"),
    ).toEqual([]);
    expect(colorViolations("assets/logo.svg", '<path fill="#fff" />')).toEqual(
      [],
    );
    expect(
      colorViolations("view.test.tsx", '<div className="bg-white" />'),
    ).toEqual([]);
  });

  it("cho phép token, tiện ích kích thước và liên kết có fragment", () => {
    expect(
      colorViolations(
        "view.tsx",
        '<a href="#abc" className="bg-surface text-shadow-sm bg-size-[auto_4rem]" />',
      ),
    ).toEqual([]);
    expect(
      colorViolations(
        "view.css",
        '#abc { color: var(--ink); background-image: url("https://example.com/bg-white#fff"); }',
      ),
    ).toEqual([]);
  });
});
