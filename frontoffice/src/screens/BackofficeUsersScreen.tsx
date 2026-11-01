import { useEffect, useState, type FormEvent } from 'react';
import {
  changeBackofficeUserRole,
  createBackofficeUser,
  listBackofficeUsers,
  messageOf,
  RequestError,
  resetBackofficeUserPassword,
  setBackofficeUserActive,
  updateBackofficeUserName,
} from '../api';
import { roleLabel } from '../labels';
import type { BackofficeUser } from '../types';

function takePassword(form: HTMLFormElement): string {
  const password = String(new FormData(form).get('password') ?? '');
  const input = form.elements.namedItem('password');
  if (input instanceof HTMLInputElement) {
    input.value = '';
  }
  return password;
}

function backofficeRole(value: string): 'AUTHORITY' | 'ADMIN' | null {
  return value === 'AUTHORITY' || value === 'ADMIN' ? value : null;
}

export function BackofficeUsersScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  const [users, setUsers] = useState<BackofficeUser[]>([]);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    listBackofficeUsers()
      .then((items) => {
        if (active) {
          setUsers(items);
        }
      })
      .catch((err: unknown) => {
        if (!active) {
          return;
        }
        if (err instanceof RequestError && err.status === 401) {
          onSignedOut('La sesión venció. Entrá de nuevo.');
          return;
        }
        setError(messageOf(err, 'No se pudieron cargar los usuarios.'));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [onSignedOut]);

  async function run(action: () => Promise<unknown>, success: string) {
    setError(null);
    setNotice(null);
    try {
      await action();
      setUsers(await listBackofficeUsers());
      setNotice(success);
    } catch (err) {
      if (err instanceof RequestError && err.status === 401) {
        onSignedOut('La sesión venció. Entrá de nuevo.');
        return;
      }
      setError(messageOf(err, 'No se pudo completar la operación.'));
    }
  }

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const role = backofficeRole(String(data.get('role') ?? ''));
    const username = String(data.get('username') ?? '').trim();
    const fullName = String(data.get('fullName') ?? '').trim();
    const password = takePassword(form);
    if (!role) {
      setNotice(null);
      setError('El rol tiene que ser AUTHORITY o ADMIN.');
      return;
    }
    await run(async () => {
      await createBackofficeUser({ username, fullName, password, role });
      form.reset();
    }, 'Usuario creado.');
  }

  return (
    <>
      <h2>Usuarios</h2>
      {notice && <p className="ok">{notice}</p>}
      {error && <p className="error">{error}</p>}
      <table>
        <thead>
          <tr>
            <th>Usuario</th>
            <th>Nombre</th>
            <th>Rol</th>
            <th>Activo</th>
            <th>Acciones</th>
          </tr>
        </thead>
        <tbody>
          {loading && (
            <tr>
              <td colSpan={5}>Cargando…</td>
            </tr>
          )}
          {!loading && users.length === 0 && (
            <tr>
              <td colSpan={5}>No hay usuarios.</td>
            </tr>
          )}
          {!loading &&
            users.map((user) => (
              <tr key={`${user.id}-${user.fullName ?? ''}-${user.role}-${user.active}`}>
                <td>{user.username}</td>
                <td>{user.fullName ?? ''}</td>
                <td>{roleLabel(user.role)}</td>
                <td>{user.active ? 'Sí' : 'No'}</td>
                <td>
                  <form
                    onSubmit={(event) => {
                      event.preventDefault();
                      const fullName = String(new FormData(event.currentTarget).get('fullName') ?? '');
                      void run(
                        () => updateBackofficeUserName(user.id, fullName),
                        'Nombre actualizado.',
                      );
                    }}
                  >
                    <label>
                      Nombre
                      <input name="fullName" defaultValue={user.fullName ?? ''} maxLength={200} />
                    </label>
                    <button type="submit">Modificar nombre</button>
                  </form>
                  <form
                    onSubmit={(event) => {
                      event.preventDefault();
                      const role = backofficeRole(String(new FormData(event.currentTarget).get('role') ?? ''));
                      if (!role) {
                        setNotice(null);
                        setError('El rol tiene que ser AUTHORITY o ADMIN.');
                        return;
                      }
                      void run(() => changeBackofficeUserRole(user.id, role), 'Rol actualizado.');
                    }}
                  >
                    <label>
                      Rol
                      <select name="role" defaultValue={user.role === 'ADMIN' ? 'ADMIN' : 'AUTHORITY'}>
                        <option value="AUTHORITY">Autoridad</option>
                        <option value="ADMIN">Administrador</option>
                      </select>
                    </label>
                    <button type="submit">Cambiar rol</button>
                  </form>
                  <button
                    type="button"
                    onClick={() =>
                      void run(
                        () => setBackofficeUserActive(user.id, !user.active),
                        user.active ? 'Usuario desactivado.' : 'Usuario activado.',
                      )
                    }
                  >
                    {user.active ? 'Desactivar' : 'Activar'}
                  </button>
                  <form
                    onSubmit={(event) => {
                      event.preventDefault();
                      const password = takePassword(event.currentTarget);
                      void run(
                        () => resetBackofficeUserPassword(user.id, password),
                        'Contraseña restablecida.',
                      );
                    }}
                  >
                    <label>
                      Contraseña nueva
                      <input type="password" name="password" autoComplete="new-password" required />
                    </label>
                    <button type="submit">Restablecer contraseña</button>
                  </form>
                </td>
              </tr>
            ))}
        </tbody>
      </table>

      <h2>Nuevo usuario</h2>
      <form onSubmit={(event) => void create(event)}>
        <label>
          Usuario
          <input name="username" maxLength={60} autoComplete="off" required />
        </label>
        <label>
          Nombre
          <input name="fullName" maxLength={200} autoComplete="off" />
        </label>
        <label>
          Contraseña
          <input type="password" name="password" autoComplete="new-password" required />
        </label>
        <label>
          Rol
          <select name="role" defaultValue="AUTHORITY" required>
            <option value="AUTHORITY">Autoridad</option>
            <option value="ADMIN">Administrador</option>
          </select>
        </label>
        <button type="submit">Crear</button>
      </form>
    </>
  );
}
