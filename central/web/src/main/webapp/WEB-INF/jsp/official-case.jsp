<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Resolver caso</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de funcionario — ${user.name}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/official/cases">Volver a la bandeja</a>
    <a href="${pageContext.request.contextPath}/official">Ruta del viaje</a>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <c:if test="${detail == null}">
        <h2>Caso</h2>
        <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
    </c:if>
    <c:if test="${detail != null}">
        <h2>Caso ${detail.id}</h2>
        <c:if test="${param.sent != null}"><p class="ok">Resolución registrada.</p></c:if>
        <c:if test="${error != null}"><p class="error"><c:out value="${error}"/></p></c:if>
        <p>Tipo: <c:set var="type" value="${detail.type}"/><%@ include file="case-type.jspf" %></p>
        <p>Estado: <c:set var="status" value="${detail.status}"/><%@ include file="case-status.jspf" %></p>
        <p>Empresa: <c:out value="${empty detail.companyName ? 'Sin empresa asociada' : detail.companyName}"/>
            · Vehículo: <c:out value="${empty detail.licensePlate ? 'Sin vehículo asociado' : detail.licensePlate}"/></p>
        <p>Notificado: ${detail.notificationDate}</p>
        <h3>Evidencia</h3>
        <p class="texto"><c:out value="${empty detail.evidence ? 'Sin evidencia cargada.' : detail.evidence}"/></p>
        <h3>Descargo</h3>
        <p class="texto"><c:out value="${empty detail.defense ? 'La empresa no presentó descargo.' : detail.defense}"/></p>
        <c:if test="${not empty detail.grounds}">
            <h3>Fundamento de la resolución</h3>
            <p class="texto"><c:out value="${detail.grounds}"/></p>
        </c:if>
        <c:if test="${detail.status == 'NOTIFICADA' || detail.status == 'EN_DESCARGO'}">
            <form method="post" action="${pageContext.request.contextPath}/official/cases">
                <input type="hidden" name="id" value="${detail.id}">
                <input type="hidden" name="version" value="${detail.version}">
                <label>Decisión
                    <select name="decision" required>
                        <option value="CONFIRMAR">Confirmar la infracción</option>
                        <option value="DESESTIMAR">Desestimar la infracción</option>
                    </select>
                </label>
                <label>Fundamento
                    <textarea name="fundamento" required minlength="10" maxlength="2000"></textarea>
                </label>
                <div class="actions"><button type="submit">Resolver</button></div>
            </form>
        </c:if>
    </c:if>
</main>
</body>
</html>
