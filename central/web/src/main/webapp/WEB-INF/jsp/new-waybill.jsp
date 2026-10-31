<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Nueva Guia</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Nueva Guia de Viaje — ${user.companyName}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/waybills">Volver al listado</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Alta de Guia (CUC-05)</h2>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/waybills/new">
        <label>Rubro del cliente
            <select name="industryId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="industry" items="${industries}">
                    <option value="${industry.id}" <c:if test="${form.industryId == industry.id}">selected</c:if>>${industry.name}</option>
                </c:forEach>
            </select>
        </label>

        <label>Tipo de carga
            <select name="cargoTypeId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="cargoType" items="${cargoTypes}">
                    <option value="${cargoType.id}" <c:if test="${form.cargoTypeId == cargoType.id}">selected</c:if>>${cargoType.name}</option>
                </c:forEach>
            </select>
        </label>

        <label>Volumen (t)
            <input type="number" name="volume" step="0.001" min="0.001" required
                   value="${form.volume}">
        </label>

        <label>Fecha del viaje
            <input type="date" name="tripDate" required value="${form.tripDate}">
        </label>

        <label>Origen
            <input type="text" name="origin" required maxlength="200" value="${form.origin}">
        </label>

        <label>Dirección de origen
            <input type="text" name="originAddress" required maxlength="200" value="${form.originAddress}">
        </label>

        <label>Destino
            <input type="text" name="destination" required maxlength="200" value="${form.destination}">
        </label>

        <label>Dirección de destino
            <input type="text" name="destinationAddress" required maxlength="200" value="${form.destinationAddress}">
        </label>

        <div class="actions">
            <button type="submit" name="action" value="save">Guardar sin asignar (A2)</button>
            <button type="submit" name="action" value="assign">Crear y asignar ahora (A1)</button>
        </div>
    </form>
</main>
</body>
</html>
