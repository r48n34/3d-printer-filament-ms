import "@mantine/core/styles.css";
import "@mantine/dates/styles.css";
import "@mantine/notifications/styles.css";
import { createTheme, MantineProvider } from "@mantine/core";
import { ModalsProvider } from "@mantine/modals";
import { Notifications } from "@mantine/notifications";
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";

import App from "./App";

import "./index.css";
import "./App.css";
import "./detail-history.css";
import { registerServiceWorker } from "./pwa";

const theme = createTheme({
    primaryColor: "copper",
    primaryShade: 7,
    colors: {
        copper: [
            "#eff6ef",
            "#e1eee2",
            "#c6dfca",
            "#a4cdae",
            "#7bb490",
            "#559a77",
            "#327e60",
            "#21664d",
            "#174f3c",
            "#123e30",
        ],
    },
    defaultRadius: "md",
    fontFamily:
        '"Instrument Sans Variable", "Instrument Sans", ui-sans-serif, system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    headings: {
        fontFamily:
            '"Bricolage Grotesque", "Instrument Sans Variable", ui-sans-serif, system-ui, sans-serif',
        fontWeight: "650",
    },
    components: {
        Button: { defaultProps: { radius: "md" } },
        Modal: {
            defaultProps: {
                radius: "24px",
                overlayProps: { backgroundOpacity: 0.55, blur: 3 },
            },
        },
        Notifications: { defaultProps: { radius: "md" } },
    },
});

createRoot(document.getElementById("root")!).render(
    <StrictMode>
        <MantineProvider theme={theme} defaultColorScheme="light">
            <Notifications position="top-right" />
            <ModalsProvider>
                <BrowserRouter>
                    <App />
                </BrowserRouter>
            </ModalsProvider>
        </MantineProvider>
    </StrictMode>,
);

registerServiceWorker();
