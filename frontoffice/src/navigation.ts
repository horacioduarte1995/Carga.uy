const ID = /^[1-9]\d*$/;

export type OfficialView =
  | { name: 'ruta'; waybillId: string | null }
  | { name: 'viajes' }
  | { name: 'viaje'; id: number }
  | { name: 'pesajes' }
  | { name: 'bandeja' }
  | { name: 'caso'; id: number }
  | { name: 'empresas' }
  | { name: 'empresa'; id: number; focus?: 'permisos' }
  | { name: 'permisos' };

export type CitizenView =
  | { name: 'vehiculos' }
  | { name: 'empresa' }
  | { name: 'guias'; created: string | null; assigned: string | null; error: string | null }
  | { name: 'nueva' }
  | { name: 'asignar'; id: number }
  | { name: 'casos' }
  | { name: 'caso'; id: number }
  | { name: 'avisos' };

export type AdminView = { name: 'usuarios' } | { name: 'funcionarios' } | { name: 'parametros' } | { name: 'nodos' };

export type AuthorityView = { name: 'reportes' } | { name: 'habilitados'; lista: 'empresas' | 'vehiculos' };

export function readAdminView(): AdminView {
  const [path] = hashParts();
  const parts = path.split('/').filter(Boolean);
  if (parts[0] === 'parametros') {
    return { name: 'parametros' };
  }
  if (parts[0] === 'nodos') {
    return { name: 'nodos' };
  }
  if (parts[0] === 'funcionarios') {
    return { name: 'funcionarios' };
  }
  return { name: 'usuarios' };
}

export function readAuthorityView(): AuthorityView {
  const [path, query = ''] = hashParts();
  const parts = path.split('/').filter(Boolean);
  if (parts[0] === 'vehiculos-habilitados' || (parts[0] === 'habilitados' && new URLSearchParams(query).get('lista') === 'vehiculos')) {
    return { name: 'habilitados', lista: 'vehiculos' };
  }
  if (parts[0] === 'empresas-habilitadas' || parts[0] === 'habilitados') {
    return { name: 'habilitados', lista: 'empresas' };
  }
  return { name: 'reportes' };
}

export type PublicView = { name: 'validar' } | { name: 'estadisticas' };

export function readPublicView(): PublicView | null {
  const [path] = hashParts();
  const parts = path.split('/').filter(Boolean);
  if (parts[0] === 'validar') {
    return { name: 'validar' };
  }
  if (parts[0] === 'estadisticas' || parts[0] === 'inicio' || parts[0] === 'ingresar') {
    return { name: 'estadisticas' };
  }
  return null;
}

export function readOfficialView(): OfficialView {
  const [path, query = ''] = hashParts();
  const parts = path.split('/').filter(Boolean);
  if (parts[0] === 'viajes' && parts[1] && ID.test(parts[1])) {
    return { name: 'viaje', id: Number(parts[1]) };
  }
  if (parts[0] === 'viajes') {
    return { name: 'viajes' };
  }
  if (parts[0] === 'pesajes') {
    return { name: 'pesajes' };
  }
  if (parts[0] === 'bandeja') {
    return { name: 'bandeja' };
  }
  if (parts[0] === 'caso' && parts[1] && ID.test(parts[1])) {
    return { name: 'caso', id: Number(parts[1]) };
  }
  if (parts[0] === 'empresas' && parts[1] && ID.test(parts[1])) {
    const focus = new URLSearchParams(query).get('seccion');
    return {
      name: 'empresa',
      id: Number(parts[1]),
      focus: focus === 'permisos' ? 'permisos' : undefined,
    };
  }
  if (parts[0] === 'empresas') {
    return { name: 'empresas' };
  }
  if (parts[0] === 'permisos') {
    return { name: 'permisos' };
  }
  const waybillId = new URLSearchParams(query).get('waybillId');
  return {
    name: 'ruta',
    waybillId: waybillId && ID.test(waybillId) ? waybillId : null,
  };
}

export function readCitizenView(): CitizenView {
  const [path, query = ''] = hashParts();
  const parts = path.split('/').filter(Boolean);
  const params = new URLSearchParams(query);
  if (parts[0] === 'guias' && parts[1] === 'nueva') {
    return { name: 'nueva' };
  }
  if (parts[0] === 'guias' && parts[1] === 'asignar') {
    const id = params.get('id');
    if (id && ID.test(id)) {
      return { name: 'asignar', id: Number(id) };
    }
  }
  if (parts[0] === 'guias') {
    return {
      name: 'guias',
      created: params.get('created'),
      assigned: params.get('assigned'),
      error: params.get('error'),
    };
  }
  if (parts[0] === 'casos' && parts[1] && ID.test(parts[1])) {
    return { name: 'caso', id: Number(parts[1]) };
  }
  if (parts[0] === 'casos') {
    return { name: 'casos' };
  }
  if (parts[0] === 'avisos') {
    return { name: 'avisos' };
  }
  if (parts[0] === 'empresa') {
    return { name: 'empresa' };
  }
  return { name: 'vehiculos' };
}

export function isCitizenHash(hash: string): boolean {
  const path = hash.replace(/^#/, '').split('?')[0];
  return path.startsWith('/vehiculos') || path.startsWith('/guias') || path.startsWith('/casos') || path.startsWith('/avisos')
    || path === '/empresa' || path.startsWith('/empresa/');
}

function hashParts(): [string, string] {
  const raw = window.location.hash.replace(/^#/, '');
  const [path, query = ''] = raw.split('?');
  return [path, query];
}
