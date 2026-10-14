<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Asignar Guia</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilo.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Asignacion de vehiculo y chofer — Guia #${guia.id}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/viajes">Volver al listado</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Asignar Guia (flujo A1)</h2>

    <p>
        Viaje: <strong>${guia.fechaViaje}</strong> —
        ${guia.origen} → ${guia.destino}<br>
        Carga: ${guia.tipoCarga.nombre} (${guia.volumen} kg) — Rubro: ${guia.rubro.nombre}
    </p>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/viajes/asignar">
        <input type="hidden" name="guiaId" value="${guia.id}">

        <label>Vehiculo habilitado (PNC e ITV vigentes)
            <select name="vehiculoId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="v" items="${vehiculos}">
                    <option value="${v.id}">${v.matricula} — ${v.configuracion}</option>
                </c:forEach>
            </select>
        </label>

        <label>Chofer
            <select name="choferId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="c" items="${choferes}">
                    <option value="${c.id}">${c.nombre} (CI ${c.cedula})</option>
                </c:forEach>
            </select>
        </label>

        <div class="acciones">
            <button type="submit">Confirmar asignacion</button>
        </div>
    </form>

    <c:if test="${empty vehiculos}">
        <p class="error">No hay vehiculos habilitados para la fecha del viaje.</p>
    </c:if>
</main>
</body>
</html>
