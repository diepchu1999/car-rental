import { useRef, useState } from "react";
import type { FormEvent } from "react";
import {
  readMapPosition,
  readVietnamDate,
  seatOptions,
  vietnamDateTimeToIso,
  vietnamTime,
} from "../search-criteria";
import { fuelLabels, transmissionLabels } from "../types";
import type { SearchBranch, SearchPosition } from "../types";
import { RentalDateField } from "./RentalDateField";
import { SearchMap } from "./SearchMap";

function SearchSelect({
  label,
  name,
  options,
  value,
}: {
  label: string;
  name: string;
  options: Readonly<Record<string, string>>;
  value: string;
}) {
  return (
    <label className="customer-field">
      {label}
      <select
        name={name}
        defaultValue={
          Object.hasOwn(options, value) ? value : Object.keys(options)[0]
        }
      >
        {Object.entries(options).map(([option, label]) => (
          <option key={option} value={option}>
            {label}
          </option>
        ))}
      </select>
    </label>
  );
}

export function SearchForm({
  initial,
  branches,
  onSearch,
}: {
  initial: URLSearchParams;
  branches: readonly SearchBranch[];
  onSearch: (params: URLSearchParams) => void;
}) {
  const [position, setPosition] = useState(() => readMapPosition(initial));
  const [startDay, setStartDay] = useState<Date | undefined>(() =>
    readVietnamDate(initial.get("startInclusive")),
  );
  const [endDay, setEndDay] = useState<Date | undefined>(() =>
    readVietnamDate(initial.get("endExclusive")),
  );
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
    onSearch(params);
  }

  return (
    <form className="customer-card grid gap-6" onSubmit={submit}>
      <section aria-labelledby="search-position-title">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
          <h2 id="search-position-title" className="text-lg font-bold">
            Vị trí tìm xe
          </h2>
          <button
            type="button"
            className="customer-button"
            onClick={locate}
            disabled={locating}
          >
            {locating ? "Đang lấy vị trí…" : "Dùng vị trí của tôi"}
          </button>
        </div>
        {positionNote && (
          <p role="status" className="mb-3 text-sm text-muted">
            {positionNote}
          </p>
        )}
        <SearchMap
          position={position}
          branches={branches}
          onPosition={changePosition}
        />
      </section>

      <div className="grid gap-5 lg:grid-cols-2">
        <fieldset className="min-w-0">
          <legend className="mb-3 text-lg font-bold">
            Thời gian thuê{" "}
            <span className="text-sm font-normal text-muted">
              (giờ Việt Nam)
            </span>
          </legend>
          <div className="grid gap-3 sm:grid-cols-[minmax(0,1fr)_minmax(0,8rem)]">
            <RentalDateField
              label="Ngày nhận xe"
              date={startDay}
              onChange={setStartDay}
            />
            <label className="customer-field">
              Giờ nhận
              <input
                type="time"
                name="startTime"
                defaultValue={vietnamTime(startDay)}
                required
              />
            </label>
            <RentalDateField
              label="Ngày trả xe"
              date={endDay}
              onChange={setEndDay}
            />
            <label className="customer-field">
              Giờ trả
              <input
                type="time"
                name="endTime"
                defaultValue={vietnamTime(endDay)}
                required
              />
            </label>
          </div>
        </fieldset>
        <fieldset className="min-w-0">
          <legend className="mb-3 text-lg font-bold">Hình thức thuê</legend>
          <div className="grid gap-3 sm:grid-cols-2">
            <SearchSelect
              label="Gói thuê"
              name="rentalType"
              options={{ DAILY: "Theo ngày", HOURLY: "Theo giờ" }}
              value={initial.get("rentalType") ?? "DAILY"}
            />
            <label className="customer-field">
              Bán kính (km)
              <input
                type="number"
                name="radiusKm"
                step="any"
                placeholder="Mặc định"
                defaultValue={initial.get("radiusKm") ?? ""}
              />
            </label>
          </div>
          <p className="mt-3 text-sm text-muted">
            Tự lái · Nhận và trả tại chi nhánh.
          </p>
        </fieldset>
      </div>

      <fieldset className="min-w-0 border-t border-line pt-4">
        <legend className="sr-only">Bộ lọc</legend>
        <div className="grid items-end gap-3 rounded-xl bg-soft p-3 sm:grid-cols-2">
          <SearchSelect
            label="Nhiên liệu"
            name="fuelType"
            options={{ "": "Tất cả", ...fuelLabels }}
            value={initial.get("fuelType") ?? ""}
          />
          <label className="flex min-h-11 items-center gap-2 font-semibold">
            <input
              className="size-4 accent-accent"
              name="collateralFree"
              type="checkbox"
              value="true"
              defaultChecked={initial.get("collateralFree") === "true"}
            />
            Chỉ xe miễn thế chấp
          </label>
        </div>
        <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <label className="customer-field">
            Số chỗ
            <select name="seats" defaultValue={initial.get("seats") ?? ""}>
              <option value="">Tất cả</option>
              {seatOptions.map((seats) => (
                <option key={seats} value={seats}>
                  {seats} chỗ
                </option>
              ))}
            </select>
          </label>
          <SearchSelect
            label="Hộp số"
            name="transmission"
            options={{ "": "Tất cả", ...transmissionLabels }}
            value={initial.get("transmission") ?? ""}
          />
          <label className="customer-field">
            Hãng xe
            <input name="make" defaultValue={initial.get("make") ?? ""} />
          </label>
          <label className="customer-field">
            Dòng xe
            <input name="model" defaultValue={initial.get("model") ?? ""} />
          </label>
          <label className="customer-field">
            Tiền thuê từ (₫)
            <input
              name="minRentalAmount"
              type="number"
              defaultValue={initial.get("minRentalAmount") ?? ""}
            />
          </label>
          <label className="customer-field">
            Tiền thuê đến (₫)
            <input
              name="maxRentalAmount"
              type="number"
              defaultValue={initial.get("maxRentalAmount") ?? ""}
            />
          </label>
          <SearchSelect
            label="Sắp xếp"
            name="sort"
            options={{ NEAREST: "Gần nhất", PRICE_ASC: "Giá thấp đến cao" }}
            value={initial.get("sort") ?? "NEAREST"}
          />
        </div>
      </fieldset>
      {error && (
        <p role="alert" className="portal-error">
          {error}
        </p>
      )}
      <button
        type="submit"
        className="customer-button customer-button-primary w-full sm:w-auto sm:justify-self-end"
      >
        Tìm xe
      </button>
    </form>
  );
}
