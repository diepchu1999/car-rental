const paths = {
  search: "M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0zm-2 5 6 6",
  car: "M3 13 5 8l1-2h12l3 7v6h-3v-2H6v2H3zm1-1h16M6 14h2m8 0h2",
  receipt:
    "M5 3l2 1.5L9.5 3l2.5 1.5L14.5 3 17 4.5 19 3v18l-2-1.5-2.5 1.5-2.5-1.5L9.5 21 7 19.5 5 21zm4 5h6m-6 4h6",
  pin: "M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0zm-5 0a3 3 0 1 1-6 0 3 3 0 0 1 6 0",
  navigation: "m21 3-7 18-3-8-8-3z",
  map: "m2 6 6-3 8 3 6-3v15l-6 3-8-3-6 3zm6-3v15m8-12v15",
  calendar:
    "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zm2-3v6m10-6v6M3 11h18",
  filter: "M3 6h6m5 0h7M3 12h12m5 0h1M3 18h2m5 0h11M9 4v4m6 2v4M6 16v4",
  clock: "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0zm-9-5v5l3 2",
  close: "m6 6 12 12M18 6 6 18",
};

export function SearchIcon({
  name,
  size = 18,
}: {
  name: keyof typeof paths;
  size?: number;
}) {
  return (
    <svg
      aria-hidden="true"
      className="shrink-0"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d={paths[name]} />
    </svg>
  );
}
