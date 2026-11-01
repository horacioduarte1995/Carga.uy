<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Administración</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Backoffice de administración — <c:out value="${user.name}"/></p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/backoffice">Usuarios</a>
    <a href="${pageContext.request.contextPath}/backoffice/logout">Cerrar sesión</a>
</nav>
<main>
    <h2>Usuarios</h2>

    <c:if test="${param.listo != null}">
        <p class="ok">Cambios guardados.</p>
    </c:if>
    <c:if test="${error != null}">
        <p class="error"><c:out value="${error}"/></p>
    </c:if>

    <c:choose>
        <c:when test="${empty usuarios}">
            <p>No hay usuarios.</p>
        </c:when>
        <c:otherwise>
            <table>
                <thead>
                <tr>
                    <th>Usuario</th>
                    <th>Nombre</th>
                    <th>Rol</th>
                    <th>Activo</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="usuario" items="${usuarios}">
                    <tr>
                        <td><c:out value="${usuario.username}"/></td>
                        <td><c:out value="${usuario.fullName}"/></td>
                        <td><c:out value="${usuario.role}"/></td>
                        <td><c:out value="${usuario.active ? 'Sí' : 'No'}"/></td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </c:otherwise>
    </c:choose>

    <h2>Nuevo usuario</h2>
    <form method="post" action="${pageContext.request.contextPath}/backoffice/users">
        <input type="hidden" name="accion" value="crear">
        <label>Usuario
            <input type="text" name="username" maxlength="60" required>
        </label>
        <label>Nombre
            <input type="text" name="fullName" maxlength="200">
        </label>
        <label>Contraseña
            <input type="password" name="password" autocomplete="new-password" required>
        </label>
        <label>Rol
            <select name="role" required>
                <option value="AUTHORITY">Autoridad</option>
                <option value="ADMIN">Administrador</option>
            </select>
        </label>
        <button type="submit">Crear</button>
    </form>

    <c:if test="${not empty usuarios}">
        <h2>Modificar nombre</h2>
        <form method="post" action="${pageContext.request.contextPath}/backoffice/users">
            <input type="hidden" name="accion" value="modificar">
            <label>Usuario
                <select name="id" required>
                    <c:forEach var="usuario" items="${usuarios}">
                        <option value="${usuario.id}"><c:out value="${usuario.username}"/></option>
                    </c:forEach>
                </select>
            </label>
            <label>Nombre
                <input type="text" name="fullName" maxlength="200">
            </label>
            <button type="submit">Guardar</button>
        </form>

        <h2>Cambiar rol</h2>
        <form method="post" action="${pageContext.request.contextPath}/backoffice/users">
            <input type="hidden" name="accion" value="rol">
            <label>Usuario
                <select name="id" required>
                    <c:forEach var="usuario" items="${usuarios}">
                        <option value="${usuario.id}"><c:out value="${usuario.username}"/></option>
                    </c:forEach>
                </select>
            </label>
            <label>Rol
                <select name="role" required>
                    <option value="AUTHORITY">Autoridad</option>
                    <option value="ADMIN">Administrador</option>
                </select>
            </label>
            <button type="submit">Cambiar rol</button>
        </form>

        <h2>Activar o desactivar</h2>
        <form method="post" action="${pageContext.request.contextPath}/backoffice/users">
            <input type="hidden" name="accion" value="activo">
            <label>Usuario
                <select name="id" required>
                    <c:forEach var="usuario" items="${usuarios}">
                        <option value="${usuario.id}"><c:out value="${usuario.username}"/></option>
                    </c:forEach>
                </select>
            </label>
            <label>Estado
                <select name="active" required>
                    <option value="true">Activar</option>
                    <option value="false">Desactivar</option>
                </select>
            </label>
            <button type="submit">Aplicar</button>
        </form>

        <h2>Restablecer contraseña</h2>
        <form method="post" action="${pageContext.request.contextPath}/backoffice/users">
            <input type="hidden" name="accion" value="clave">
            <label>Usuario
                <select name="id" required>
                    <c:forEach var="usuario" items="${usuarios}">
                        <option value="${usuario.id}"><c:out value="${usuario.username}"/></option>
                    </c:forEach>
                </select>
            </label>
            <label>Contraseña nueva
                <input type="password" name="password" autocomplete="new-password" required>
            </label>
            <button type="submit">Restablecer</button>
        </form>
    </c:if>
</main>
</body>
</html>
