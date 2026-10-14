<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Vincular empresa</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilo.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Primera autenticacion</p>
    <p class="muted">${usuario.nombre} — ${usuario.email}</p>
</header>
<main>
    <h2>Con que empresa te vinculas</h2>
    <p>Cedula informada por gub.uy: <strong><c:out value="${empty usuario.cedula ? 'sin dato' : usuario.cedula}"/></strong></p>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <c:choose>
        <c:when test="${empty empresas}">
            <p class="error">No hay empresas cargadas en el central.</p>
        </c:when>
        <c:otherwise>
            <form method="post" action="${pageContext.request.contextPath}/perfil/empresa">
                <label>Empresa
                    <select name="empresaId" required>
                        <c:forEach var="empresa" items="${empresas}">
                            <option value="${empresa.id}">${empresa.nombre}</option>
                        </c:forEach>
                    </select>
                </label>
                <label>Rol
                    <select name="rol" required>
                        <option value="CIUDADANO">Ciudadano (representante de empresa)</option>
                        <option value="CHOFER">Chofer</option>
                        <option value="FUNCIONARIO">Funcionario</option>
                    </select>
                </label>
                <div class="acciones">
                    <button type="submit">Continuar</button>
                </div>
            </form>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>
