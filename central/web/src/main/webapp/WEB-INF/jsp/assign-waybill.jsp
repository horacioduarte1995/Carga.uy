<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Asignar Guia</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Asignacion de vehiculo y chofer — Guia #${waybill.id}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/waybills">Volver al listado</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Asignar Guia (flujo A1)</h2>

    <p>
        Viaje: <strong>${waybill.tripDate}</strong> —
        ${waybill.origin} → ${waybill.destination}<br>
        Carga: ${waybill.cargoType.name} (${waybill.volume / 1000} t) — Rubro: ${waybill.industry.name}
    </p>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/waybills/assign">
        <input type="hidden" name="waybillId" value="${waybill.id}">

        <label>Vehiculo habilitado (PNC e ITV vigentes)
            <select name="vehicleId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="vehicle" items="${vehicles}">
                    <option value="${vehicle.id}">${vehicle.licensePlate} — ${vehicle.configuration}</option>
                </c:forEach>
            </select>
        </label>

        <label>Chofer
            <select name="driverId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="driver" items="${drivers}">
                    <option value="${driver.id}">${driver.name} (CI ${driver.nationalId})</option>
                </c:forEach>
            </select>
        </label>

        <div class="actions">
            <button type="submit">Confirmar asignacion</button>
        </div>
    </form>

    <c:if test="${empty vehicles}">
        <p class="error">No hay vehiculos habilitados para la fecha del viaje.</p>
    </c:if>
</main>
</body>
</html>
