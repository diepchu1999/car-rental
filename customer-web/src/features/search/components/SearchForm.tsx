import { useRef, useState } from "react";
import type { FormEvent, ReactNode } from "react";
import homeCover from "../../../assets/pho-viet.webp";
import homeCoverSmall from "../../../assets/pho-viet-nho.webp";
import {
  readMapPosition,
  readVietnamDate,
  vietnamDateLabel,
  vietnamDateTimeToIso,
  vietnamTime,
} from "../search-criteria";
import type { SearchBranch, SearchPosition, SearchQuery } from "../types";
import { RentalDateField } from "./RentalDateField";
import { SearchFilters } from "./SearchFilters";
import { SearchIcon } from "./SearchIcon";
import { SearchMap } from "./SearchMap";

const rentalTypes = {
  DAILY: "Theo ngày",
  HOURLY: "Theo giờ",
} as const;

function timeSummary(iso: string) {
  const date = readVietnamDate(iso);
  return date
    ? vietnamDateLabel(date) + " · " + vietnamTime(date)
    : "Chưa có thông tin";
}

export function SearchForm({
  initial,
  branches,
  query,
  children,
  onSearch,
}: {
  initial: URLSearchParams;
  branches: readonly SearchBranch[];
  query: SearchQuery | null;
  children: ReactNode;
  onSearch: (params: URLSearchParams) => void;
}) {
  const [position, setPosition] = useState(() => readMapPosition(initial));
  const [startDay, setStartDay] = useState<Date | undefined>(() =>
    readVietnamDate(initial.get("startInclusive")),
  );
  const [endDay, setEndDay] = useState<Date | undefined>(() =>
    readVietnamDate(initial.get("endExclusive")),
  );
  const [rentalType, setRentalType] = useState(() =>
    initial.get("rentalType") === "HOURLY" ? "HOURLY" : "DAILY",
  );
  const [editing, setEditing] = useState(false);
  const [mapOpen, setMapOpen] = useState(false);
  const resultsMap = useRef<HTMLElement>(null);
  const showTicket = !query || editing;
  const [positionNote, setPositionNote] = useState("");
  const [locating, setLocating] = useState(false);
  const [error, setError] = useState("");
  const locationRequest = useRef(0);

  function changePosition(point: SearchPosition) {
    locationRequest.current += 1;
    setPosition(point);
    setPositionNote("");
    setLocating(false);
  }

  function locate() {
    const request = ++locationRequest.current;
    const reportUnavailable = () => {
      if (request !== locationRequest.current) return;
      setPositionNote(
        "Không lấy được vị trí. Bạn vẫn có thể đặt ghim trên bản đồ.",
      );
      setLocating(false);
      setMapOpen(true);
    };
    if (!navigator.geolocation) {
      reportUnavailable();
      return;
    }
    setLocating(true);
    setPositionNote("");
    navigator.geolocation.getCurrentPosition(({ coords }) => {
      if (request === locationRequest.current) {
        changePosition({
          latitude: coords.latitude,
          longitude: coords.longitude,
        });
      }
    }, reportUnavailable);
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (position === null) {
      setError("Hãy chọn vị trí tìm xe trên bản đồ.");
      return;
    }
    const fields = new FormData(event.currentTarget);
    const startTime = String(fields.get("startTime") ?? "");
    const endTime = String(fields.get("endTime") ?? "");
    if (!startDay || !endDay || !startTime || !endTime) {
      setError("Hãy chọn đủ ngày và giờ nhận, trả xe.");
      return;
    }
    setError("");
    fields.delete("startTime");
    fields.delete("endTime");
    const params = new URLSearchParams({
      latitude: String(position.latitude),
      longitude: String(position.longitude),
      startInclusive: vietnamDateTimeToIso(startDay, startTime),
      endExclusive: vietnamDateTimeToIso(endDay, endTime),
      driveMode: "SELF_DRIVE",
      pickupMethod: "BRANCH",
    });
    for (const [field, value] of fields) {
      if (typeof value === "string" && value.trim()) {
        params.set(field, value.trim());
      }
    }
    setEditing(false);
    onSearch(params);
  }

  const searchMap = (
    <SearchMap
      position={position}
      branches={branches}
      onPosition={changePosition}
    />
  );

  return (
    <>
      <form className="search-form" onSubmit={submit}>
        {query && (
          <>
            <div className="search-results-heading">
              <h1 className="ui-title">Kết quả tìm xe</h1>
              <button
                type="button"
                className="ui-button"
                aria-expanded={editing}
                aria-controls="search-criteria"
                onClick={() => setEditing(!editing)}
              >
                {editing ? "Ẩn tiêu chí" : "Sửa tiêu chí"}
              </button>
            </div>
            <dl
              className="search-journey"
              aria-label="Giờ thuê theo giờ Việt Nam"
            >
              <div>
                <dt>Nhận xe</dt>
                <dd>{timeSummary(query.startInclusive ?? "")}</dd>
              </div>
              <div>
                <dt>Trả xe</dt>
                <dd>{timeSummary(query.endExclusive ?? "")}</dd>
              </div>
              <div>
                <dt>Giờ Việt Nam</dt>
                <dd>
                  {query.rentalType === "HOURLY"
                    ? "Thuê theo giờ"
                    : query.rentalType === "MONTHLY"
                      ? "Thuê theo tháng"
                      : "Thuê theo ngày"}
                </dd>
              </div>
            </dl>
          </>
        )}
        <div
          id="search-criteria"
          className={query ? undefined : "search-hero"}
          hidden={!showTicket}
        >
          {!query && (
            <img
              className="search-hero-photo"
              src={homeCover}
              srcSet={homeCoverSmall + " 800w, " + homeCover + " 1500w"}
              sizes="(max-width: 760px) calc(100vw - 32px), (max-width: 1280px) 69vw, 880px"
              fetchPriority="high"
              width={1500}
              height={1000}
              alt="Ô tô trên một con phố Việt Nam"
            />
          )}
          <div className="search-ticket">
            {query ? (
              <h2 className="search-ticket-title">Tiêu chí tìm xe</h2>
            ) : (
              <h1 className="ui-title search-ticket-title">Tìm xe tự lái</h1>
            )}
            <p className="text-muted">Nhận và trả xe tại chi nhánh</p>

            <fieldset className="search-mode">
              <legend className="sr-only">Gói thuê</legend>
              {(["DAILY", "HOURLY"] as const).map((type) => (
                <label className="search-mode-option" key={type}>
                  <input
                    type="radio"
                    name="rentalType"
                    value={type}
                    checked={type === rentalType}
                    onChange={() => setRentalType(type)}
                  />
                  <span>{rentalTypes[type]}</span>
                </label>
              ))}
            </fieldset>

            <div className="search-location">
              <span className="search-field-label">Điểm tìm xe</span>
              <strong className="search-location-value">
                <SearchIcon name="pin" size={22} />
                {position ? "Đã chọn vị trí tìm xe" : "Chọn vị trí tìm xe"}
              </strong>
              <div className="search-location-actions">
                <button
                  type="button"
                  className="search-location-button"
                  onClick={locate}
                  disabled={locating}
                >
                  <SearchIcon name="navigation" size={16} />
                  {locating ? "Đang lấy vị trí…" : "Dùng vị trí hiện tại"}
                </button>
                <button
                  type="button"
                  className="search-location-button"
                  aria-expanded={query ? undefined : mapOpen}
                  aria-controls="search-map-panel"
                  onClick={() =>
                    query ? resultsMap.current?.focus() : setMapOpen(!mapOpen)
                  }
                >
                  <SearchIcon name="map" size={16} />
                  {mapOpen && !query ? "Ẩn bản đồ" : "Chọn trên bản đồ"}
                </button>
              </div>
              {positionNote && (
                <p role="status" className="text-sm text-muted">
                  {positionNote}
                </p>
              )}
              {!query && (
                <div id="search-map-panel" hidden={!mapOpen}>
                  {mapOpen && searchMap}
                </div>
              )}
            </div>

            <fieldset className="search-period">
              <legend className="sr-only">Thời gian thuê (giờ Việt Nam)</legend>
              <div className="search-time">
                <label className="search-field-label">
                  Giờ nhận
                  <input
                    type="time"
                    name="startTime"
                    defaultValue={vietnamTime(startDay)}
                    required={showTicket}
                  />
                </label>
                <RentalDateField
                  label="Ngày nhận xe"
                  date={startDay}
                  onChange={setStartDay}
                />
              </div>
              <div className="search-time">
                <label className="search-field-label">
                  Giờ trả
                  <input
                    type="time"
                    name="endTime"
                    defaultValue={vietnamTime(endDay)}
                    required={showTicket}
                  />
                </label>
                <RentalDateField
                  label="Ngày trả xe"
                  date={endDay}
                  onChange={setEndDay}
                />
              </div>
            </fieldset>

            <div className="search-action">
              <span>
                <SearchIcon name="clock" size={16} /> Giờ Việt Nam
              </span>
              <button type="submit" className="ui-button ui-button-primary">
                <SearchIcon name="search" /> Tìm xe
              </button>
            </div>
          </div>
        </div>
        <SearchFilters initial={initial} showSubmit={!showTicket} />
        {error && (
          <p role="alert" className="portal-error mt-3">
            {error}
          </p>
        )}
      </form>
      {query && (
        <div className="search-results-grid">
          <section aria-labelledby="search-list-title" className="min-w-0">
            <h2 id="search-list-title" className="sr-only">
              Danh sách xe
            </h2>
            {children}
          </section>
          <aside
            id="search-map-panel"
            ref={resultsMap}
            tabIndex={-1}
            className="search-result-map"
          >
            <h2>Bản đồ chi nhánh</h2>
            {searchMap}
          </aside>
        </div>
      )}
    </>
  );
}
