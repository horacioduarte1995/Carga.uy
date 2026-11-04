// RF-07: la empresa y el rol los asigna un funcionario por cédula; ya no se eligen acá
export function NoCompanyScreen({ cedula }: { cedula: string | null }) {
  return (
    <>
      <h2>Todavía no estás asociado a una empresa</h2>
      <p>
        Pedile a un funcionario que te asocie a tu empresa con tu cédula: <strong>{cedula ?? 'sin dato'}</strong>.
      </p>
      <p>Cuando lo haga, cerrá sesión y volvé a entrar.</p>
    </>
  );
}
