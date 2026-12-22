import { useState } from "react";
import { seatOptions } from "../search-criteria";
import { fuelLabels, transmissionLabels } from "../types";
import { SearchIcon } from "./SearchIcon";

const quickChoices = [
  ...seatOptions.map((value) => ({
    field: "seats" as const,
    value,
    label: value + " chỗ",
  })),
  { field: "transmission", value: "AUTOMATIC", label: "Số tự động" },
  { field: "fuelType", value: "ELECTRIC", label: "Xe điện" },
] as const;

const seatLabels = Object.fromEntries(
  seatOptions.map((seat) => [seat, seat + " chỗ"]),
);
const sortLabels = { NEAREST: "Gần nhất", PRICE_ASC: "Giá thấp đến cao" };

function FilterSelect({
  name,
  label,
  value,
  options,
  onChange,
}: {
  name: string;
  label: string;
  value: string;
  options: Readonly<Record<string, string>>;
  onChange: (value: string) => void;
}) {
  return (
    <label className="ui-field">
      {label}
      <select
        name={name}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">Tất cả</option>
        {Object.entries(options).map(([key, text]) => (
          <option key={key} value={key}>
            {text}
          </option>
        ))}
      </select>
    </label>
  );
}

export function SearchFilters({
  initial,
  showSubmit,
  invalidField,
}: {
  initial: URLSearchParams;
  showSubmit: boolean;
  invalidField?: string;
}) {
  const [filters, setFilters] = useState({
    seats: initial.get("seats") ?? "",
    transmission: initial.get("transmission") ?? "",
    fuelType: initial.get("fuelType") ?? "",
  });
  function setFilter(field: keyof typeof filters, value: string) {
    setFilters((previous) => ({ ...previous, [field]: value }));
  }

  return (
    <div className="search-filters">
      <div className="search-filter-bar">
        <div className="search-quick" role="group" aria-label="Lọc nhanh">
          <span className="font-semibold">Lọc nhanh</span>
          {quickChoices.map(({ field, value, label }) => {
            const active = filters[field] === value;
            return (
              <button
                key={value}
                type="button"
                aria-pressed={active}
                className="search-chip"
                onClick={() => setFilter(field, active ? "" : value)}
              >
                {label}
                {active && <SearchIcon name="close" size={14} />}
              </button>
            );
          })}
        </div>
        <label className="ui-field search-sort">
          Sắp xếp
          <select
            name="sort"
            defaultValue={
              initial.get("sort") === "PRICE_ASC" ? "PRICE_ASC" : "NEAREST"
            }
          >
            {Object.entries(sortLabels).map(([key, text]) => (
              <option key={key} value={key}>
                {text}
              </option>
            ))}
          </select>
        </label>
      </div>
      <details className="search-filter-details">
        <summary className="ui-button">
          <SearchIcon name="filter" /> Bộ lọc
        </summary>
        <div className="search-filter-body">
          <div className="search-filter-grid">
            <FilterSelect
              name="seats"
              label="Số chỗ"
              value={filters.seats}
              options={seatLabels}
              onChange={(value) => setFilter("seats", value)}
            />
            <FilterSelect
              name="transmission"
              label="Hộp số"
              value={filters.transmission}
              options={transmissionLabels}
              onChange={(value) => setFilter("transmission", value)}
            />
            <FilterSelect
              name="fuelType"
              label="Nhiên liệu"
              value={filters.fuelType}
              options={fuelLabels}
              onChange={(value) => setFilter("fuelType", value)}
            />
            <label className="ui-field">
              Hãng xe
              <input name="make" defaultValue={initial.get("make") ?? ""} />
            </label>
            <label className="ui-field">
              Dòng xe
              <input name="model" defaultValue={initial.get("model") ?? ""} />
            </label>
            <label className="ui-field">
              Bán kính (km)
              <input
                id="radiusKm"
                name="radiusKm"
                type="number"
                step="any"
                aria-invalid={invalidField === "radiusKm" || undefined}
                placeholder="Mặc định"
                defaultValue={initial.get("radiusKm") ?? ""}
              />
            </label>
            <label className="ui-field">
              Tiền thuê từ (đ)
              <input
                id="minRentalAmount"
                name="minRentalAmount"
                type="number"
                aria-invalid={invalidField === "minRentalAmount" || undefined}
                defaultValue={initial.get("minRentalAmount") ?? ""}
              />
            </label>
            <label className="ui-field">
              Tiền thuê đến (đ)
              <input
                id="maxRentalAmount"
                name="maxRentalAmount"
                type="number"
                aria-invalid={invalidField === "maxRentalAmount" || undefined}
                defaultValue={initial.get("maxRentalAmount") ?? ""}
              />
            </label>
          </div>
          <label className="search-check">
            <input
              name="collateralFree"
              type="checkbox"
              value="true"
              defaultChecked={initial.get("collateralFree") === "true"}
            />
            Chỉ xe miễn thế chấp
          </label>
        </div>
      </details>
      {showSubmit && (
        <button type="submit" className="ui-button ui-button-primary">
          Áp dụng bộ lọc
        </button>
      )}
    </div>
  );
}
