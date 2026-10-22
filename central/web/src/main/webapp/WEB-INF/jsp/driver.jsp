<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>carga.uy - Chofer</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<header>
    <h1>carga.uy</h1>
    <p>Componente movil (poc) — ${user.name}</p>
</header>
<nav>
    <a href="${pageContext.request.contextPath}/logout">Cerrar sesion</a>
</nav>
<main>
    <h2>Viaje asignado</h2>
    <p>Pantalla del chofer. En esta prueba no hay un viaje real todavia.</p>
    <p>Token de sesion para el movil, valido hasta ${tokenExpires}:</p>
    <p><code>${sessionToken}</code></p>
    <p class="muted">Si se corta la conexion despues del login, el chofer puede seguir con este token hasta que venza.</p>
</main>
</body>
</html>
