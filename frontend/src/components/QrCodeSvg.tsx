import React, { useMemo } from "react";
import QRCode from "qrcode";

type QrCodeSvgProps = {
  value: string;
  size?: number;
  label?: string;
};

/**
 * Renders a crisp, camera-scannable QR code as an inline SVG with zero external API calls.
 */
export default function QrCodeSvg({
  value,
  size = 180,
  label = "Código QR para unirse a la sala",
}: QrCodeSvgProps) {
  const { pathData, viewBoxSize } = useMemo(() => {
    const quietZone = 4;
    if (!value) {
      return { pathData: "", viewBoxSize: 29 };
    }
    try {
      const qr = QRCode.create(value, { errorCorrectionLevel: "M" });
      const modules = qr.modules;
      const count = modules.size;
      const parts: string[] = [];

      for (let r = 0; r < count; r++) {
        for (let c = 0; c < count; c++) {
          if (modules.get(r, c)) {
            parts.push(`M${c + quietZone},${r + quietZone}h1v1h-1z`);
          }
        }
      }

      return {
        pathData: parts.join(""),
        viewBoxSize: count + quietZone * 2,
      };
    } catch (_err) {
      return { pathData: "", viewBoxSize: 29 };
    }
  }, [value]);

  return (
    <div className="qr-box">
      <svg
        width={size}
        height={size}
        viewBox={`0 0 ${viewBoxSize} ${viewBoxSize}`}
        shapeRendering="crispEdges"
        role="img"
        aria-label={label}
      >
        <rect width={viewBoxSize} height={viewBoxSize} fill="#ffffff" />
        <path d={pathData} fill="#0f1218" />
      </svg>
    </div>
  );
}
