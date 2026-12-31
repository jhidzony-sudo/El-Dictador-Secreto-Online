declare module "*.png" {
  const value: string;
  export = value;
}

declare module "*.svg" {
  const value: string;
  export = value;
}

declare module "qrcode" {
  export interface QRCodeModules {
    size: number;
    data: Uint8Array;
    get(row: number, col: number): number;
  }
  export interface QRCodeObject {
    modules: QRCodeModules;
  }
  export function create(
    text: string,
    options?: { errorCorrectionLevel?: "L" | "M" | "Q" | "H" }
  ): QRCodeObject;
}
