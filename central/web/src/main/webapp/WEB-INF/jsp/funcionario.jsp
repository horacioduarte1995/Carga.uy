<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Funcionario</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/estilo.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Frontoffice de funcionario — ${usuario.nombre}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <h2>Inicio</h2>
    <p>Sesion iniciada con gub.uy.</p>
</main>
</body>
</html>
