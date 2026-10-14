<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Nueva Guia</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilo.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Nueva Guia de Viaje — ${usuario.empresaNombre}</p>
</header>

<nav>
    <a href="${pageContext.request.contextPath}/viajes">Volver al listado</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>

<main>
    <h2>Alta de Guia (CUC-05)</h2>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <form method="post" action="${pageContext.request.contextPath}/viajes/nueva">
        <label>Rubro del cliente
            <select name="rubroId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="r" items="${rubros}">
                    <option value="${r.id}" <c:if test="${form.rubroId == r.id}">selected</c:if>>${r.nombre}</option>
                </c:forEach>
            </select>
        </label>

        <label>Tipo de carga
            <select name="tipoCargaId" required>
                <option value="">-- seleccionar --</option>
                <c:forEach var="t" items="${tiposCarga}">
                    <option value="${t.id}" <c:if test="${form.tipoCargaId == t.id}">selected</c:if>>${t.nombre}</option>
                </c:forEach>
            </select>
        </label>

        <label>Volumen (kg)
            <input type="number" name="volumen" step="0.01" min="0.01" required
                   value="${form.volumen}">
        </label>

        <label>Fecha del viaje
            <input type="date" name="fechaViaje" required value="${form.fechaViaje}">
        </label>

        <label>Origen
            <input type="text" name="origen" required maxlength="200" value="${form.origen}">
        </label>

        <label>Destino
            <input type="text" name="destino" required maxlength="200" value="${form.destino}">
        </label>

        <div class="acciones">
            <button type="submit" name="accion" value="guardar">Guardar sin asignar (A2)</button>
            <button type="submit" name="accion" value="asignar">Crear y asignar ahora (A1)</button>
        </div>
    </form>
</main>
</body>
</html>
