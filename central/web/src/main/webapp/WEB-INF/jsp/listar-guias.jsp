<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Gestion de Viajes</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilo.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de empresa — ${usuario.empresaNombre}</p>
    <p class="muted">Usuario: ${usuario.nombre}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/viajes">Listado de Guias</a>
    <a href="${pageContext.request.contextPath}/viajes/nueva">Nueva Guia</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Gestion de Viajes de Carga</h2>

    <c:if test="${param.creada != null}">
        <p class="ok">Guia #${param.creada} creada (Pendiente de asignacion).</p>
    </c:if>
    <c:if test="${param.asignada != null}">
        <p class="ok">Guia #${param.asignada} asignada correctamente.</p>
    </c:if>
    <c:if test="${param.error != null}">
        <p class="error">${param.error}</p>
    </c:if>

    <table>
        <thead>
        <tr>
            <th>ID</th>
            <th>Fecha viaje</th>
            <th>Rubro</th>
            <th>Tipo carga</th>
            <th>Volumen</th>
            <th>Origen</th>
            <th>Destino</th>
            <th>Estado</th>
            <th></th>
        </tr>
        </thead>
        <tbody>
        <c:forEach var="g" items="${guias}">
            <tr>
                <td>${g.id}</td>
                <td>${g.fechaViaje}</td>
                <td>${g.rubro.nombre}</td>
                <td>${g.tipoCarga.nombre}</td>
                <td>${g.volumen}</td>
                <td>${g.origen}</td>
                <td>${g.destino}</td>
                <td>${g.estado}</td>
                <td>
                    <c:if test="${g.estado.name() == 'PENDIENTE_ASIGNACION'}">
                        <a href="${pageContext.request.contextPath}/viajes/asignar?id=${g.id}">Asignar</a>
                    </c:if>
                    <c:if test="${g.estado.name() == 'ASIGNADA'}">
                        ${g.vehiculo.matricula} / ${g.chofer.nombre}
                    </c:if>
                </td>
            </tr>
        </c:forEach>
        <c:if test="${empty guias}">
            <tr><td colspan="9">No hay guias. Crea una con "Nueva Guia".</td></tr>
        </c:if>
        </tbody>
    </table>
</main>
</body>
</html>
