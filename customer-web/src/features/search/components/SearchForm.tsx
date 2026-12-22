import { useLayoutEffect, useRef, useState } from "react";
import type { FormEvent, ReactNode } from "react";
import homeCover from "../../../assets/pho-viet.webp";
import homeCoverSmall from "../../../assets/pho-viet-nho.webp";
import { NoticeNotification } from "../../../shared/components/Notification";
import {
  readMapPosition,
  readVietnamDate,
  rentalPeriodError,
  vietnamDateLabel,
  vietnamDateTimeToIso,
  vietnamMidnight,
  vietnamTime,
} from "../search-criteria";
import type { RentalPeriod } from "../search-criteria";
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
  initialPeriod,
  today,
  branches,
  query,
  children,
  onSearch,
}: {
  initial: URLSearchParams;
  initialPeriod: RentalPeriod;
  today: Date;
  branches: readonly SearchBranch[];
  query: SearchQuery | null;
  children: ReactNode;
  onSearch: (params: URLSearchParams) => void;
}) {
  const [position, setPosition] = useState(() => readMapPosition(initial));
  const [period, setPeriod] = useState(initialPeriod);
  const { startDay, endDay, startTime, endTime } = period;
  const [rentalType, setRentalType] = useState(() =>
    initial.get("rentalType") === "HOURLY" ? "HOURLY" : "DAILY",
  );
  const [editing, setEditing] = useState(false);
  const [mapOpen, setMapOpen] = useState(false);
  const form = useRef<HTMLFormElement>(null);
  const resultsMap = useRef<HTMLElement>(null);
  const showTicket = !query || editing;
  const [positionFailure, setPositionFailure] = useState<number | null>(null);
  const [locating, setLocating] = useState(false);
  const [submitError, setSubmitError] = useState<{
    message: string;
    field: string;
  } | null>(null);
  const error = submitError ?? rentalPeriodError(period, today);
  const locationRequest = useRef(0);

  useLayoutEffect(() => {
    if (!submitError) return;
    const field = form.current?.querySelector<HTMLElement>(
      `#${submitError.field}`,
    );
    const details = field?.closest("details");
    if (details) details.open = true;
    field?.focus();
  }, [submitError]);

  function changePeriod(change: Partial<RentalPeriod>) {
    setPeriod((previous) => ({ ...previous, ...change }));
    setSubmitError(null);
  }

  function clearError(field: string) {
    setSubmitError((previous) => (previous?.field === field ? null : previous));
  }

  function changePosition(point: SearchPosition) {
    locationRequest.current += 1;
    setPosition(point);
    setPositionFailure(null);
    clearError("search-location");
    setLocating(false);
  }

  function locate() {
    const request = ++locationRequest.current;
    const reportUnavailable = () => {
      if (request !== locationRequest.current) return;
      setPositionFailure(request);
      clearError("search-location");
      setLocating(false);
      setMapOpen(true);
    };
    if (!navigator.geolocation) {
      reportUnavailable();
      return;
    }
    setLocating(true);
    setPositionFailure(null);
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
    const periodError = rentalPeriodError(period, vietnamMidnight());
    if (periodError) {
      setEditing(true);
      setSubmitError(periodError);
      return;
    }
    if (position === null) {
      setPositionFailure(null);
      setEditing(true);
      setSubmitError({
        message: "Hãy chọn vị trí tìm xe trên bản đồ.",
        field: "search-location",
      });
      return;
    }
    if (!startDay || !endDay || !startTime || !endTime) {
      const missing = [
        ["startDay", startDay],
        ["startTime", startTime],
        ["endDay", endDay],
        ["endTime", endTime],
      ] as const;
      const field = missing.find(([, value]) => !value)?.[0] ?? "startDay";
      setEditing(true);
      setSubmitError({
        message: "Hãy chọn đủ ngày và giờ nhận, trả xe.",
        field,
      });
      return;
    }
    setSubmitError(null);
    const fields = new FormData(event.currentTarget);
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

  function handleInvalid(event: FormEvent<HTMLFormElement>) {
    const input = event.target;
    if (!(input instanceof HTMLInputElement)) return;
    event.preventDefault();
    // The browser fires an invalid event for each failing control in form order.
    if (event.currentTarget.querySelector("input:invalid") !== input) return;
    const label = input.labels?.[0]?.textContent?.trim();
    const valueType = input.type === "time" ? "giờ" : "số";
    setSubmitError({
      field: input.id,
      message: label
        ? `Hãy nhập ${valueType} hợp lệ cho “${label}”.`
        : `Hãy nhập ${valueType} hợp lệ.`,
    });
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
      {positionFailure !== null && (
        <NoticeNotification
          tone="error"
          message="Không lấy được vị trí. Bạn vẫn có thể đặt ghim trên bản đồ."
          event={positionFailure}
        />
      )}
      {error && (
        <NoticeNotification
          tone="error"
          message={error.message}
          event={submitError ?? period}
        />
      )}
      <form
        ref={form}
        className="search-form"
        onInvalid={handleInvalid}
        onChange={({ target }) => {
          if (target instanceof HTMLInputElement && target.validity.valid) {
            clearError(target.id);
          }
        }}
        onSubmit={submit}
      >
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
                  id="search-location"
                  aria-invalid={error?.field === "search-location" || undefined}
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
                    id="startTime"
                    type="time"
                    name="startTime"
                    value={startTime}
                    onChange={(event) =>
                      changePeriod({ startTime: event.target.value })
                    }
                    aria-required={showTicket}
                    aria-invalid={error?.field === "startTime" || undefined}
                  />
                </label>
                <RentalDateField
                  id="startDay"
                  label="Ngày nhận xe"
                  date={startDay}
                  today={today}
                  maxDay={endDay}
                  invalid={error?.field === "startDay"}
                  onChange={(day) =>
                    changePeriod({ startDay: vietnamMidnight(day.getTime()) })
                  }
                />
              </div>
              <div className="search-time">
                <label className="search-field-label">
                  Giờ trả
                  <input
                    id="endTime"
                    type="time"
                    name="endTime"
                    value={endTime}
                    onChange={(event) =>
                      changePeriod({ endTime: event.target.value })
                    }
                    aria-required={showTicket}
                    aria-invalid={error?.field === "endTime" || undefined}
                  />
                </label>
                <RentalDateField
                  id="endDay"
                  label="Ngày trả xe"
                  date={endDay}
                  today={today}
                  minDay={startDay}
                  invalid={error?.field === "endDay"}
                  onChange={(day) =>
                    changePeriod({ endDay: vietnamMidnight(day.getTime()) })
                  }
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
        <SearchFilters
          initial={initial}
          showSubmit={!showTicket}
          invalidField={error?.field}
        />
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
