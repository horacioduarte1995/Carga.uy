import { permitStatusLabel } from '../labels';
import type { PermitStatus } from '../types';

// YYYY-MM-DD a DD/MM/YYYY
function day(date: string): string {
  const [year, month, dayOfMonth] = date.split('-');
  return `${dayOfMonth}/${month}/${year}`;
}

// La fecha de vigencia de un PNC o una ITV y su estado. El estado lo calcula el central (RF-08)
export function PermitCell({
  validUntil,
  status,
  feminine = false,
}: {
  validUntil: string | null;
  status: PermitStatus;
  feminine?: boolean;
}) {
  return (
    <>
      {validUntil && <>{day(validUntil)} </>}
      <span className={`permit permit-${status.toLowerCase()}`}>{permitStatusLabel(status, feminine)}</span>
    </>
  );
}
