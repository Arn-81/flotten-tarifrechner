import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import Wurzel from "./gesamt/Wurzel";
import "./styles.css";
import "./gesamt/gesamt.css";

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <Wurzel />
  </StrictMode>,
);
