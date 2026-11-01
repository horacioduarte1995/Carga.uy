export function AuthorityHomeScreen({ onSignedOut }: { onSignedOut: (message?: string) => void }) {
  // El tablero todavía no llama al servidor. onSignedOut queda para el mismo contrato del resto.
  void onSignedOut;
  return (
    <>
      <h2>Reportes</h2>
      <p>Pendiente. El tablero de reportes se implementa aparte.</p>
    </>
  );
}
