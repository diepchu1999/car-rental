import { Link } from "react-router";
import { fuelLabels, transmissionLabels } from "../types";
import type { SearchVehicle } from "../types";

const money = new Intl.NumberFormat("vi-VN", {
  style: "currency",
  currency: "VND",
});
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
      <p className="customer-card">
        Chưa tìm thấy xe phù hợp. Bạn có thể đổi vị trí, thời gian hoặc bộ lọc.
      </p>
    );
  }
  return (
    <ul className="grid gap-4 md:grid-cols-2">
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
        return (
          <li
            key={vehicle.code ?? index}
            className="customer-card flex min-w-0 flex-col gap-4 sm:p-6"
          >
            <div>
              <h3 className="text-xl font-bold wrap-anywhere">{name}</h3>
              <div className="mt-2 flex flex-wrap gap-x-3 gap-y-1 text-sm text-muted">
                {vehicle.seats !== undefined && (
                  <span>{vehicle.seats} chỗ</span>
                )}
                {transmission && <span>{transmission}</span>}
                {fuel && <span>{fuel}</span>}
                {vehicle.collateralFree === true && (
                  <span className="rounded bg-soft px-2 font-semibold text-accent-strong">
                    Miễn thế chấp
                  </span>
                )}
              </div>
            </div>
            {vehicle.branch && (
              <div className="border-t border-line pt-3 text-sm wrap-anywhere">
                <p className="font-semibold">{vehicle.branch.name}</p>
                <p className="text-muted">{vehicle.branch.address}</p>
                {vehicle.distanceMeters !== undefined && (
                  <p className="mt-1 text-muted">
                    Cách điểm tìm xe {formatDistance(vehicle.distanceMeters)}
                  </p>
                )}
              </div>
            )}
            <div className="mt-auto flex flex-wrap items-end justify-between gap-3">
              {vehicle.rentalAmount !== undefined && (
                <div>
                  <p className="text-2xl font-bold tabular-nums">
                    {money.format(vehicle.rentalAmount)}
                  </p>
                  <p className="text-xs text-muted">
                    Tiền thuê cả kỳ · chưa gồm bảo hiểm
                  </p>
                </div>
              )}
              {vehicle.code && (
                <Link
                  to={`/bao-gia?${params}`}
                  className="customer-button customer-button-primary"
                  aria-label={`Xem giá ${name}`}
                >
                  Xem giá
                </Link>
              )}
            </div>
          </li>
        );
      })}
    </ul>
  );
}
