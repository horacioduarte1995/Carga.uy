<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Sin empresa</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p class="muted">${user.name} — ${user.email}</p>
</header>
<main>
    <h2>Todavía no estás asociado a una empresa</h2>
    <%-- RF-07: la empresa y el rol los asigna un funcionario por cédula; ya no se eligen acá --%>
    <p>Pedile a un funcionario que te asocie a tu empresa con tu cédula:
        <strong><c:out value="${empty user.nationalId ? 'sin dato' : user.nationalId}"/></strong>.</p>
    <p>Cuando lo haga, volvé a entrar.</p>
</main>
</body>
</html>
