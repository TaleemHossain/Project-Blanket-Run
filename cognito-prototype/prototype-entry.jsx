import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import PrototypeApp from './PrototypeApp.jsx';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <PrototypeApp />
  </StrictMode>,
);
