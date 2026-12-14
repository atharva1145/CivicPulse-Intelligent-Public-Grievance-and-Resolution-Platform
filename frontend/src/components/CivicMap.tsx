import { useEffect, useRef } from 'react';
import L from 'leaflet';
import { PUNE_WARD_ZONES } from '../data/puneWards';
import type { ComplaintResponse } from '../types';

interface CivicMapProps {
  complaints?: ComplaintResponse[];
  selectedLat?: number;
  selectedLng?: number;
  pickerMode?: boolean;
  showWards?: boolean;
  heightClass?: string;
  onSelectLocation?: (lat: number, lng: number) => void;
  onSelectComplaint?: (complaint: ComplaintResponse) => void;
}

const SLA_COLOR: Record<string, string> = {
  ON_TRACK: '#059669',
  MET: '#0d9488',
  AT_RISK: '#d97706',
  BREACHED: '#e11d48',
};

export function CivicMap({
  complaints = [],
  selectedLat = 18.5204,
  selectedLng = 73.8567,
  pickerMode = false,
  showWards = false,
  heightClass = 'h-[420px]',
  onSelectLocation,
  onSelectComplaint,
}: CivicMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const wardsLayerRef = useRef<L.LayerGroup | null>(null);
  const markersLayerRef = useRef<L.LayerGroup | null>(null);
  const pickerMarkerRef = useRef<L.CircleMarker | null>(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current).setView([selectedLat, selectedLng], pickerMode ? 14 : 12);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);

    const wardsLayer = L.layerGroup().addTo(map);
    const markersLayer = L.layerGroup().addTo(map);
    mapRef.current = map;
    wardsLayerRef.current = wardsLayer;
    markersLayerRef.current = markersLayer;

    if (pickerMode) {
      map.on('click', (e: L.LeafletMouseEvent) => {
        onSelectLocation?.(Number(e.latlng.lat.toFixed(6)), Number(e.latlng.lng.toFixed(6)));
      });
    }

    return () => {
      map.remove();
      mapRef.current = null;
      wardsLayerRef.current = null;
      markersLayerRef.current = null;
      pickerMarkerRef.current = null;
    };
  }, []);

  useEffect(() => {
    const wardsLayer = wardsLayerRef.current;
    if (!wardsLayer) return;
    wardsLayer.clearLayers();
    if (!showWards) return;

    const countsByWard = new Map<string, number>();
    for (const c of complaints) {
      if (c.wardZone) {
        countsByWard.set(c.wardZone, (countsByWard.get(c.wardZone) || 0) + 1);
      }
    }

    for (const ward of PUNE_WARD_ZONES) {
      const count = countsByWard.get(ward.wardName) || 0;
      const heatColor = count >= 3 ? '#dc2626' : count >= 2 ? '#d97706' : '#2563eb';
      const poly = L.polygon(ward.polygon, {
        color: heatColor,
        weight: 1.5,
        dashArray: '4 4',
        fillColor: heatColor,
        fillOpacity: 0.08 + Math.min(0.22, count * 0.05),
      });
      poly.bindTooltip(`${ward.wardName}: ${count} grievance(s)`, { sticky: true });
      poly.addTo(wardsLayer);

      if (count > 0) {
        L.circle(ward.center, {
          radius: 750 + count * 350,
          color: heatColor,
          weight: 1,
          fillColor: heatColor,
          fillOpacity: 0.14,
        })
          .bindTooltip(`${ward.wardName} Hotspot (${count})`)
          .addTo(wardsLayer);
      }
    }
  }, [showWards, complaints]);

  useEffect(() => {
    const map = mapRef.current;
    const layer = markersLayerRef.current;
    if (!map || !layer) return;

    layer.clearLayers();

    for (const c of complaints) {
      const color = c.status === 'DUPLICATE_LINKED' ? '#7c3aed' : SLA_COLOR[c.slaStatus] || '#2563eb';
      const marker = L.circleMarker([c.latitude, c.longitude], {
        radius: c.severity === 'CRITICAL' ? 10 : 8,
        color: '#ffffff',
        weight: 2,
        fillColor: color,
        fillOpacity: 0.9,
      });

      const popupHtml = `
        <div style="min-width:200px;font-family:system-ui,sans-serif">
          <div style="font-size:11px;font-weight:700;color:#475569">${c.serviceRequestId} &bull; ${c.categoryDisplayName}</div>
          <div style="font-size:13px;font-weight:700;color:#0f172a;margin:3px 0">${escapeHtml(c.title)}</div>
          <div style="font-size:11px;color:#64748b">${escapeHtml(c.address)}</div>
          <div style="margin-top:6px;font-size:11px;font-weight:600;color:${color}">
            ${c.status} &bull; ${c.slaStatus}${c.escalationLevel > 0 ? ` (L${c.escalationLevel})` : ''}
          </div>
        </div>
      `;
      marker.bindPopup(popupHtml);
      marker.on('click', () => {
        onSelectComplaint?.(c);
      });
      marker.addTo(layer);
    }
  }, [complaints, onSelectComplaint]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map || !pickerMode) return;

    if (pickerMarkerRef.current) {
      pickerMarkerRef.current.setLatLng([selectedLat, selectedLng]);
    } else {
      pickerMarkerRef.current = L.circleMarker([selectedLat, selectedLng], {
        radius: 11,
        color: '#1d4ed8',
        weight: 3,
        fillColor: '#3b82f6',
        fillOpacity: 0.55,
      }).addTo(map);
    }
    map.panTo([selectedLat, selectedLng]);
  }, [selectedLat, selectedLng, pickerMode]);

  return (
    <div className="relative rounded-xl overflow-hidden border border-slate-200 shadow-sm bg-slate-100">
      <div ref={containerRef} className={`w-full ${heightClass}`} />
      {pickerMode && (
        <div className="absolute bottom-3 left-3 z-[400] bg-white/95 backdrop-blur px-3 py-1.5 rounded-lg shadow text-xs font-medium text-slate-700 border border-slate-200">
          Click anywhere on the OpenStreetMap to pin exact GPS coordinates
        </div>
      )}
    </div>
  );
}

function escapeHtml(text: string): string {
  return text
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');
}
