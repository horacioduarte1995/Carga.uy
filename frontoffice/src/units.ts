/** El central guarda kilos. La pantalla pide y muestra toneladas. */

export function tonnesText(kg: number): string {
  const tonnes = Math.round((kg / 1000) * 1000) / 1000;
  return String(tonnes);
}

export function kgFromTonnes(text: string): number {
  return Number(text.replace(',', '.')) * 1000;
}
