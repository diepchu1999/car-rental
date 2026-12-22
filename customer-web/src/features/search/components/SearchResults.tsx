import { Link } from "react-router";
import { VehiclePhoto } from "../../../shared/components/VehiclePhoto";
import { fuelLabels, transmissionLabels } from "../types";
import type { SearchVehicle } from "../types";
import "./SearchResults.css";

const money = new Intl.NumberFormat("vi-VN");
const distance = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 1 });

function formatDistance(meters: number) {
  return meters >= 1000
    ? `${distance.format(meters / 1000)} km`
    : `${distance.format(meters)} m`;
}

export function SearchResults({
  vehicles,
  criteria,
}: {
  vehicles: readonly SearchVehicle[];
  criteria: string;
}) {
  if (vehicles.length === 0) {
    return (
      <div className="ui-card" role="status">
        <p className="font-display text-2xl leading-tight font-semibold">
          Chưa tìm thấy xe phù hợp
        </p>
        <p className="mt-2 text-muted">
          Bạn có thể đổi vị trí, thời gian hoặc bộ lọc.
        </p>
      </div>
    );
  }
  return (
    <ul className="search-result-list">
      {vehicles.map((vehicle, index) => {
        const name =
          [vehicle.make, vehicle.model].filter(Boolean).join(" ") ||
          vehicle.code ||
          "Xe thuê";
        const params = new URLSearchParams(criteria);
        if (vehicle.code) params.set("vehicle", vehicle.code);
        const fuel =
          vehicle.fuelType && Object.hasOwn(fuelLabels, vehicle.fuelType)
            ? fuelLabels[vehicle.fuelType as keyof typeof fuelLabels]
            : undefined;
        const transmission =
          vehicle.transmission &&
          Object.hasOwn(transmissionLabels, vehicle.transmission)
            ? transmissionLabels[
                vehicle.transmission as keyof typeof transmissionLabels
              ]
            : undefined;
        const attributes = [
          vehicle.seats === undefined ? undefined : `${vehicle.seats} chỗ`,
          transmission,
          fuel,
        ].filter(Boolean);
        return (
          <li key={vehicle.code ?? index} className="search-result">
            <div className="search-result__photo">
              <VehiclePhoto alt={name} />
            </div>
            <div className="search-result__details">
              <h3 className="text-2xl leading-tight font-semibold">{name}</h3>
              {attributes.length > 0 && (
                <p className="mt-1 text-sm text-muted">
                  {attributes.join(" · ")}
                </p>
              )}
              {vehicle.collateralFree === true && (
                <p className="mt-2 w-fit rounded-md bg-ok-bg px-2 py-1 text-xs font-semibold text-ok-ink">
                  Miễn thế chấp
                </p>
              )}
              {vehicle.branch && (
                <div className="mt-2 text-sm">
                  <p className="font-semibold">{vehicle.branch.name}</p>
                  <p className="text-muted">{vehicle.branch.address}</p>
                  {vehicle.distanceMeters !== undefined && (
                    <p className="mt-1 text-muted">
                      Cách điểm tìm xe {formatDistance(vehicle.distanceMeters)}
                    </p>
                  )}
                </div>
              )}
            </div>
            {(vehicle.rentalAmount !== undefined || vehicle.code) && (
              <div className="search-result__rate">
                {vehicle.rentalAmount !== undefined && (
                  <div>
                    <p className="font-display text-[1.75rem] leading-none font-semibold text-accent tabular-nums">
                      {money.format(vehicle.rentalAmount)}đ
                    </p>
                    <p className="mt-1 text-xs text-muted">
                      Tiền thuê cả kỳ · chưa gồm bảo hiểm
                    </p>
                  </div>
                )}
                {vehicle.code && (
                  <Link
                    to={`/bao-gia?${params}`}
                    className="search-result__quote"
                    aria-label={`Xem giá ${name}`}
                  >
                    Xem giá
                    <svg
                      aria-hidden="true"
                      viewBox="0 0 24 24"
                      width="16"
                      height="16"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="2"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    >
                      <path d="M5 12h14m-7-7 7 7-7 7" />
                    </svg>
                  </Link>
                )}
              </div>
            )}
          </li>
        );
      })}
    </ul>
  );
}
