import L from "leaflet";
import type { LatLngTuple, Map as LeafletMap } from "leaflet";
import markerUrl from "leaflet/dist/images/marker-icon.png";
import markerRetinaUrl from "leaflet/dist/images/marker-icon-2x.png";
import markerShadowUrl from "leaflet/dist/images/marker-shadow.png";
import { useEffect, useRef } from "react";
import {
  MapContainer,
  Marker,
  Popup,
  TileLayer,
  useMapEvents,
  ZoomControl,
} from "react-leaflet";
import "leaflet/dist/leaflet.css";
import type { SearchBranch, SearchPosition } from "../types";

const vietnamCenter: LatLngTuple = [16, 107.5];
const positionIcon = L.icon({
  iconUrl: markerUrl,
  iconRetinaUrl: markerRetinaUrl,
  shadowUrl: markerShadowUrl,
  iconSize: [25, 41],
  iconAnchor: [12, 41],
  shadowSize: [41, 41],
});
const branchIcon = L.divIcon({
  className: "search-branch-pin",
  iconSize: [18, 18],
  iconAnchor: [9, 9],
});

function SelectPosition({
  position,
  onPosition,
}: {
  position: SearchPosition | null;
  onPosition: (position: SearchPosition) => void;
}) {
  const map = useMapEvents({
    click({ latlng }) {
      const { lat, lng } = latlng.wrap();
      onPosition({ latitude: lat, longitude: lng });
    },
  });

  useEffect(() => {
    if (position === null) return;
    const point: LatLngTuple = [position.latitude, position.longitude];
    if (map.getZoom() < 12) map.setView(point, 12);
    else if (!map.getBounds().contains(point)) map.panTo(point);
  }, [map, position]);

  return (
    position && (
      <Marker
        position={[position.latitude, position.longitude]}
        icon={positionIcon}
        title="Điểm tìm xe đã chọn"
        alt="Điểm tìm xe đã chọn"
        draggable
        eventHandlers={{
          dragend({ target }) {
            const { lat, lng } = (target as L.Marker).getLatLng().wrap();
            onPosition({ latitude: lat, longitude: lng });
          },
        }}
      />
    )
  );
}

/** Ghim xanh là điểm tìm; các ghim tròn lấy toạ độ nhận xe từ BR-808. */
export function SearchMap({
  position,
  branches,
  onPosition,
}: {
  position: SearchPosition | null;
  branches: readonly SearchBranch[];
  onPosition: (position: SearchPosition) => void;
}) {
  const mapRef = useRef<LeafletMap>(null);
  const appliedPosition = useRef(position);
  const initialCenter: LatLngTuple = position
    ? [position.latitude, position.longitude]
    : vietnamCenter;
  const tileUrl = import.meta.env.VITE_MAP_TILE_URL;
  const attribution = import.meta.env.VITE_MAP_ATTRIBUTION;
  const attributionUrl = import.meta.env.VITE_MAP_ATTRIBUTION_URL;

  useEffect(() => {
    const map = mapRef.current;
    const origin = appliedPosition.current;
    if (!map || !origin || branches.length === 0) return;
    const points: LatLngTuple[] = [
      [origin.latitude, origin.longitude],
      ...branches.map(({ latitude, longitude }): LatLngTuple => [
        latitude,
        longitude,
      ]),
    ];
    if (points.some((point) => !map.getBounds().contains(point))) {
      map.fitBounds(points, { padding: [24, 24], maxZoom: 13 });
    }
  }, [branches]);

  function selectMapCenter() {
    const center = mapRef.current?.getCenter().wrap();
    if (center) onPosition({ latitude: center.lat, longitude: center.lng });
  }

  return (
    <div className="overflow-hidden rounded-xl border border-line">
      <div
        role="region"
        aria-label="Bản đồ tìm xe"
        className="relative isolate"
      >
        <MapContainer
          ref={mapRef}
          center={initialCenter}
          zoom={position ? 12 : 5}
          scrollWheelZoom={false}
          attributionControl={false}
          zoomControl={false}
          className="h-64 bg-soft md:h-80"
        >
          <ZoomControl zoomInTitle="Phóng to" zoomOutTitle="Thu nhỏ" />
          {tileUrl && <TileLayer url={tileUrl} />}
          <SelectPosition position={position} onPosition={onPosition} />
          {branches.map((branch) => (
            <Marker
              key={branch.code}
              position={[branch.latitude, branch.longitude]}
              icon={branchIcon}
              title={branch.name}
              alt={branch.name}
            >
              <Popup>
                <strong>{branch.name}</strong>
                <br />
                {branch.address}
              </Popup>
            </Marker>
          ))}
        </MapContainer>
        {tileUrl && attribution && (
          <div className="absolute right-0 bottom-0 z-500 bg-white/95 px-2 py-1 text-xs text-ink">
            {attributionUrl ? (
              <a
                href={attributionUrl}
                className="underline"
                target="_blank"
                rel="noreferrer"
              >
                {attribution}
              </a>
            ) : (
              attribution
            )}
          </div>
        )}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 px-3 py-2">
        <span className="text-sm text-muted" aria-live="polite">
          {position
            ? `Đã ghim ${position.latitude.toFixed(5)}, ${position.longitude.toFixed(5)}`
            : "Chạm vào bản đồ để đặt ghim."}
        </span>
        <button
          type="button"
          className="customer-button"
          onClick={selectMapCenter}
        >
          Ghim tâm bản đồ
        </button>
      </div>
    </div>
  );
}
