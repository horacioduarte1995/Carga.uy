<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Vincular empresa</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Primera autenticacion</p>
    <p class="muted">${user.name} — ${user.email}</p>
</header>
<main>
    <h2>Con que empresa te vinculas</h2>
    <p>Cedula informada por gub.uy: <strong><c:out value="${empty user.nationalId ? 'sin dato' : user.nationalId}"/></strong></p>

    <c:if test="${error != null}">
        <p class="error">${error}</p>
    </c:if>

    <c:choose>
        <c:when test="${empty companies}">
            <p class="error">No hay empresas cargadas en el central.</p>
        </c:when>
        <c:otherwise>
            <form method="post" action="${pageContext.request.contextPath}/profile/company">
                <label>Empresa
                    <select name="companyId" required>
                        <c:forEach var="company" items="${companies}">
                            <option value="${company.id}">${company.name}</option>
                        </c:forEach>
                    </select>
                </label>
                <label>Rol
                    <select name="role" required>
                        <option value="CITIZEN">Ciudadano (representante de empresa)</option>
                        <option value="DRIVER">Chofer</option>
                        <option value="OFFICIAL">Funcionario</option>
                    </select>
                </label>
                <div class="actions">
                    <button type="submit">Continuar</button>
                </div>
            </form>
        </c:otherwise>
    </c:choose>
</main>
</body>
</html>
