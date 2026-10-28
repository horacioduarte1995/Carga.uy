<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Caso</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de empresa — ${user.companyName}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/cases">Volver a los casos</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <c:if test="${detail == null}">
        <h2>Caso</h2>
        <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
    </c:if>
    <c:if test="${detail != null}">
        <h2>Caso ${detail.id}</h2>
        <c:if test="${param.sent != null}"><p class="ok">Descargo presentado.</p></c:if>
        <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
        <p>Tipo: <c:set var="type" value="${detail.type}"/><%@ include file="case-type.jspf" %></p>
        <p>Estado: <c:set var="status" value="${detail.status}"/><%@ include file="case-status.jspf" %></p>
        <p>Notificado: ${detail.notificationDate}</p>
        <h3>Evidencia</h3>
        <p class="texto"><c:out value="${empty detail.evidence ? 'Sin evidencia cargada.' : detail.evidence}"/></p>
        <h3>Descargo</h3>
        <c:if test="${detail.defense != null}">
            <p class="texto"><c:out value="${detail.defense}"/></p>
        </c:if>
        <c:if test="${detail.status == 'NOTIFICADA'}">
            <form method="post" action="${pageContext.request.contextPath}/cases">
                <input type="hidden" name="id" value="${detail.id}">
                <label>Texto del descargo
                    <textarea name="texto" required maxlength="2000"></textarea>
                </label>
                <div class="actions"><button type="submit">Presentar descargo</button></div>
            </form>
        </c:if>
        <c:if test="${detail.defense == null && detail.status != 'NOTIFICADA'}">
            <p>No hay descargo.</p>
        </c:if>
        <c:if test="${not empty detail.grounds}">
            <h3>Fundamento de la resolución</h3>
            <p class="texto"><c:out value="${detail.grounds}"/></p>
        </c:if>
    </c:if>
</main>
</body>
</html>
