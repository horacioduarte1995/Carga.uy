<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Iniciar sesion</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
</header>
<main>

    <c:if test="${param.error != null}">
        <p class="error"><c:out value="${param.error}"/></p>
    </c:if>
    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <%-- gub.uy: el ambiente de prueba responde invalid_client.
    <form method="get" action="${pageContext.request.contextPath}/login/gubuy">
        <button type="submit">Iniciar sesion con gub.uy</button>
    </form>
    --%>
    <form method="get" action="${pageContext.request.contextPath}/login/keycloak">
        <button type="submit">Iniciar sesion con Keycloak</button>
    </form>
    <p>juan.perez / juan.perez (chofer, cedula 12345678). ana.lopez / ana.lopez (cedula 11111111).</p>
</main>
</body>
</html>
