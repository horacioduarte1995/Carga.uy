<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Bandeja</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de funcionario — ${user.name}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/official">Ruta del viaje</a>
    <a href="${pageContext.request.contextPath}/official/cases">Bandeja</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <h2>Casos pendientes de resolución</h2>
    <p class="muted">Detectados, notificados o en descargo.</p>
    <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
    <table>
        <thead>
        <tr><th>N°</th><th>Tipo</th><th>Estado</th><th>Notificación</th><th>Empresa</th><th></th></tr>
        </thead>
        <tbody>
        <c:forEach var="item" items="${cases}">
            <tr>
                <td>${item.id}</td>
                <td><c:set var="type" value="${item.type}"/><%@ include file="case-type.jspf" %></td>
                <td><c:set var="status" value="${item.status}"/><%@ include file="case-status.jspf" %></td>
                <td>${item.notificationDate}</td>
                <td><c:out value="${empty item.companyName ? 'Sin empresa asociada' : item.companyName}"/></td>
                <td><a href="${pageContext.request.contextPath}/official/cases?id=${item.id}">Abrir</a></td>
            </tr>
        </c:forEach>
        <c:if test="${empty cases}">
            <tr><td colspan="6">No hay casos pendientes.</td></tr>
        </c:if>
        </tbody>
    </table>
</main>
</body>
</html>
