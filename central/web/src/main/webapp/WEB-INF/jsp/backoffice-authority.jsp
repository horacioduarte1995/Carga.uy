<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Autoridad</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Backoffice de autoridad — <c:out value="${user.name}"/></p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/backoffice/reports">Reportes</a>
    <a href="${pageContext.request.contextPath}/backoffice/logout">Cerrar sesión</a>
</nav>
<main>
    <h2>Reportes</h2>
    <p>Pendiente. El tablero de reportes se implementa aparte.</p>
</main>
</body>
</html>
