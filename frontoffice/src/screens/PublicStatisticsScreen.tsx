import { useEffect, useState } from 'react';
import { messageOf, publicStatistics } from '../api';
import type { PublicStatisticRow, PublicStatistics } from '../types';

function tonnes(volumeKg: number): string {
  return (volumeKg / 1000).toLocaleString('es-UY', { maximumFractionDigits: 1 });
}

function StatisticTable({ caption, rows }: { caption: string; rows: PublicStatisticRow[] }) {
  if (rows.length === 0) {
    return null;
  }
  return (
    <>
      <h3>{caption}</h3>
      <table>
        <thead>
          <tr>
            <th>{caption}</th>
            <th>Empresas</th>
            <th>Viajes</th>
            <th>Toneladas</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.label}>
              <td>{row.label}</td>
              <td>{row.companies}</td>
              <td>{row.trips}</td>
              <td>{tonnes(row.volumeKg)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}

// AC020: estadísticas que no identifican empresa, vehículo ni chofer
export function PublicStatisticsScreen() {
  const [industry, setIndustry] = useState('');
  const [cargoType, setCargoType] = useState('');
  const [data, setData] = useState<PublicStatistics | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError(null);
    publicStatistics(industry, cargoType)
      .then((loaded) => {
        if (active) {
          setData(loaded);
        }
      })
      .catch((err: unknown) => {
        if (active) {
          setData(null);
          setError(messageOf(err, 'No se pudo cargar el listado.'));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [industry, cargoType]);

  const threshold = data?.threshold ?? 5;

  return (
    <section>
      <h2>Información pública</h2>
      <p>
        Viajes y carga declarados, agrupados por rubro y por tipo de carga.
      </p>
      <form onSubmit={(event) => event.preventDefault()}>
        <label>
          Rubro
          <select value={industry} onChange={(event) => setIndustry(event.target.value)}>
            <option value="">Todos</option>
            {(data?.industries ?? []).map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Tipo de carga
          <select value={cargoType} onChange={(event) => setCargoType(event.target.value)}>
            <option value="">Todos</option>
            {(data?.cargoTypes ?? []).map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
      </form>
      {loading && <p>Cargando…</p>}
      {error && <p className="error">{error}</p>}
      {data && !data.published && !loading && (
        <p className="error">Este corte no se publica: reúne menos de {data.threshold} empresas distintas.</p>
      )}
      {data?.published && !loading && (
        <>
          <StatisticTable caption="Rubro" rows={data.byIndustry} />
          <StatisticTable caption="Tipo de carga" rows={data.byCargo} />
        </>
      )}
    </section>
  );
}
