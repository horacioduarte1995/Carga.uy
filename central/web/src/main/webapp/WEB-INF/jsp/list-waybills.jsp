<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Gestion de Viajes</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de empresa — ${user.companyName}</p>
    <p class="muted">Usuario: ${user.name}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/waybills">Listado de Guias</a>
    <a href="${pageContext.request.contextPath}/waybills/new">Nueva Guia</a>
    <a href="${pageContext.request.contextPath}/cases">Casos</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Gestion de Viajes de Carga</h2>

    <c:if test="${param.created != null}">
        <p class="ok">Guia #${param.created} creada (Pendiente de asignacion).</p>
    </c:if>
    <c:if test="${param.assigned != null}">
        <p class="ok">Guia #${param.assigned} asignada correctamente.</p>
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
            <th>Volumen (t)</th>
            <th>Origen</th>
            <th>Destino</th>
            <th>Estado</th>
            <th></th>
        </tr>
        </thead>
        <tbody>
        <c:forEach var="waybill" items="${waybills}">
            <tr>
                <td>${waybill.id}</td>
                <td>${waybill.tripDate}</td>
                <td>${waybill.industry.name}</td>
                <td>${waybill.cargoType.name}</td>
                <td>${waybill.volume / 1000}</td>
                <td>${waybill.origin}</td>
                <td>${waybill.destination}</td>
                <%-- El estado se guarda con el nombre del enum, en inglés; la pantalla sigue en español --%>
                <td>
                    <c:choose>
                        <c:when test="${waybill.status.name() == 'PENDING_ASSIGNMENT'}">Pendiente de asignación</c:when>
                        <c:when test="${waybill.status.name() == 'ASSIGNED'}">Asignada</c:when>
                        <c:when test="${waybill.status.name() == 'IN_PROGRESS'}">En curso</c:when>
                        <c:when test="${waybill.status.name() == 'FINISHED'}">Finalizada</c:when>
                        <c:otherwise>${waybill.status}</c:otherwise>
                    </c:choose>
                </td>
                <td>
                    <c:if test="${waybill.status.name() == 'PENDING_ASSIGNMENT'}">
                        <a href="${pageContext.request.contextPath}/waybills/assign?id=${waybill.id}">Asignar</a>
                    </c:if>
                    <c:if test="${waybill.status.name() == 'ASSIGNED'}">
                        ${waybill.vehicle.licensePlate} / ${waybill.driver.name}
                    </c:if>
                </td>
            </tr>
        </c:forEach>
        <c:if test="${empty waybills}">
            <tr><td colspan="9">No hay guias. Crea una con "Nueva Guia".</td></tr>
        </c:if>
        </tbody>
    </table>
</main>
</body>
</html>
