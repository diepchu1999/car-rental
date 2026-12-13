import L from "leaflet";
import type { LatLngTuple, Map as LeafletMap } from "leaflet";
import {
  useEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { createPortal } from "react-dom";
import {
  MapContainer,
  Marker,
  Popup,
  TileLayer,
  useMap,
  useMapEvents,
} from "react-leaflet";
import "leaflet/dist/leaflet.css";
import type { SearchBranch, SearchPosition } from "../types";
import "./SearchMap.css";

const vietnamCenter: LatLngTuple = [16, 107.5];
const reduceMotionQuery = "(prefers-reduced-motion: reduce)";
const searchPointTitle = "Điểm tìm xe đã chọn";
const positionIcon = L.divIcon({
  className: "search-point-pin",
  iconSize: [44, 44],
  iconAnchor: [22, 22],
});

function subscribeToReducedMotion(update: () => void) {
  const media = window.matchMedia?.(reduceMotionQuery);
  media?.addEventListener("change", update);
  return () => media?.removeEventListener("change", update);
}

function readReducedMotion() {
  return window.matchMedia?.(reduceMotionQuery).matches ?? false;
}

function SelectPosition({
  position,
  onPosition,
  reduceMotion,
}: {
  position: SearchPosition | null;
  onPosition: (position: SearchPosition) => void;
  reduceMotion: boolean;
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
    const options = reduceMotion ? { animate: false } : undefined;
    if (map.getZoom() < 12) map.setView(point, 12, options);
    else if (!map.getBounds().contains(point)) map.panTo(point, options);
  }, [map, position, reduceMotion]);

  return (
    position && (
      <Marker
        position={[position.latitude, position.longitude]}
        icon={positionIcon}
        title={searchPointTitle}
        keyboard={false}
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

function BranchMarker({
  branch,
  reduceMotion,
}: {
  branch: SearchBranch;
  reduceMotion: boolean;
}) {
  const icon = useMemo(() => {
    const label = document.createElement("span");
    label.textContent = branch.name;
    return L.divIcon({
      className: "search-branch-pin",
      html: label,
      iconSize: undefined,
      iconAnchor: [0, 0],
      popupAnchor: [0, -44],
    });
  }, [branch.name]);

  return (
    <Marker
      position={[branch.latitude, branch.longitude]}
      icon={icon}
      title={branch.name}
      autoPanOnFocus={!reduceMotion}
      eventHandlers={{
        popupopen({ target, popup }) {
          (target as L.Marker)
            .getElement()
            ?.setAttribute("aria-expanded", "true");
          const close = popup
            .getElement()
            ?.querySelector(".leaflet-popup-close-button");
          close?.setAttribute("aria-label", "Đóng thông tin chi nhánh");
          close?.setAttribute("title", "Đóng thông tin chi nhánh");
        },
        popupclose({ target }) {
          (target as L.Marker)
            .getElement()
            ?.setAttribute("aria-expanded", "false");
        },
        add({ target }) {
          (target as L.Marker)
            .getElement()
            ?.setAttribute("aria-expanded", "false");
        },
      }}
    >
      <Popup autoPan={!reduceMotion}>
        <strong>{branch.name}</strong>
        <br />
        {branch.address}
      </Popup>
    </Marker>
  );
}

function MapZoom({ reduceMotion }: { reduceMotion: boolean }) {
  const map = useMap();
  const [zoom, setZoom] = useState(() => map.getZoom());
  useMapEvents({ zoomend: () => setZoom(map.getZoom()) });

  function changeZoom(step: number) {
    map.setZoom(
      map.getZoom() + step,
      reduceMotion ? { animate: false } : undefined,
    );
  }

  return (
    <div className="search-map-zoom" role="group" aria-label="Thu phóng bản đồ">
      <button
        type="button"
        aria-label="Phóng to"
        className="ui-button"
        disabled={zoom >= map.getMaxZoom()}
        onClick={() => changeZoom(1)}
      >
        +
      </button>
      <button
        type="button"
        aria-label="Thu nhỏ"
        className="ui-button"
        disabled={zoom <= map.getMinZoom()}
        onClick={() => changeZoom(-1)}
      >
        −
      </button>
    </div>
  );
}

/** Ghim tròn chọn điểm tìm. Ghim nhãn biểu diễn các chi nhánh trả về theo BR-808. */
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
  const [zoomTarget, setZoomTarget] = useState<HTMLDivElement | null>(null);
  const reduceMotion = useSyncExternalStore(
    subscribeToReducedMotion,
    readReducedMotion,
    () => false,
  );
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
    const { x, y } = map.getSize();
    const padding: L.PointTuple = [Math.min(92, x / 4), Math.min(52, y / 4)];
    const innerViewport = L.bounds(padding, [x - padding[0], y - padding[1]]);
    if (
      points.some(
        (point) => !innerViewport.contains(map.latLngToContainerPoint(point)),
      )
    ) {
      map.fitBounds(points, {
        padding,
        maxZoom: 13,
        animate: reduceMotion ? false : undefined,
      });
    }
  }, [branches, reduceMotion]);

  function selectMapCenter() {
    const center = mapRef.current?.getCenter().wrap();
    if (center) onPosition({ latitude: center.lat, longitude: center.lng });
  }

  return (
    <div className="search-map-card">
      <div
        role="region"
        aria-label="Bản đồ tìm xe"
        className="search-map-region"
      >
        <MapContainer
          key={reduceMotion ? "reduced" : "default"}
          ref={mapRef}
          center={initialCenter}
          zoom={position ? 12 : 5}
          scrollWheelZoom={false}
          attributionControl={false}
          zoomControl={false}
          zoomAnimation={!reduceMotion}
          fadeAnimation={!reduceMotion}
          markerZoomAnimation={!reduceMotion}
          inertia={!reduceMotion}
          className="search-leaflet"
        >
          {tileUrl && <TileLayer url={tileUrl} />}
          <SelectPosition
            position={position}
            onPosition={onPosition}
            reduceMotion={reduceMotion}
          />
          {branches.map((branch) => (
            <BranchMarker
              key={branch.code}
              branch={branch}
              reduceMotion={reduceMotion}
            />
          ))}
          {zoomTarget &&
            createPortal(<MapZoom reduceMotion={reduceMotion} />, zoomTarget)}
        </MapContainer>
        {tileUrl && attribution && (
          <p className="search-map-credit">
            {attributionUrl ? (
              <>
                Dữ liệu bản đồ{" "}
                <a href={attributionUrl} target="_blank" rel="noreferrer">
                  {attribution}
                </a>
              </>
            ) : (
              attribution
            )}
          </p>
        )}
      </div>
      <div className="search-map-footer">
        <span className="text-sm text-muted" aria-live="polite">
          {position
            ? `Đã ghim ${position.latitude.toFixed(5)}, ${position.longitude.toFixed(5)}`
            : "Chạm vào bản đồ để đặt ghim."}
        </span>
        <div className="search-map-actions">
          <div ref={setZoomTarget} />
          <button type="button" className="ui-button" onClick={selectMapCenter}>
            Ghim tâm bản đồ
          </button>
        </div>
      </div>
    </div>
  );
}
