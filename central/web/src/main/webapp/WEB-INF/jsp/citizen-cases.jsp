<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Casos</title>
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
    <a href="${pageContext.request.contextPath}/cases">Casos</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <h2>Casos de fiscalización</h2>
    <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
    <table>
        <thead>
        <tr><th>N°</th><th>Tipo</th><th>Estado</th><th>Notificación</th><th></th></tr>
        </thead>
        <tbody>
        <c:forEach var="item" items="${cases}">
            <tr>
                <td>${item.id}</td>
                <td><c:set var="type" value="${item.type}"/><%@ include file="case-type.jspf" %></td>
                <td><c:set var="status" value="${item.status}"/><%@ include file="case-status.jspf" %></td>
                <td>${item.notificationDate}</td>
                <td><a href="${pageContext.request.contextPath}/cases?id=${item.id}">Ver</a></td>
            </tr>
        </c:forEach>
        <c:if test="${empty cases}">
            <tr><td colspan="5">No hay casos para tu empresa.</td></tr>
        </c:if>
        </tbody>
    </table>
</main>
</body>
</html>
