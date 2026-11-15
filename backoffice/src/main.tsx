import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BackofficeApp } from './App';
import '../../frontoffice/src/styles.css';
import './theme.css';

document.documentElement.dataset.theme = 'backoffice';

const root = document.getElementById('root');
if (!root) {
  throw new Error('No está el contenedor de la aplicación.');
}
createRoot(root).render(
  <StrictMode>
    <BackofficeApp />
  </StrictMode>,
);
