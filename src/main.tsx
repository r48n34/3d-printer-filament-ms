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
import { registerServiceWorker } from "./pwa";

const theme = createTheme({
    primaryColor: "cobalt",
    primaryShade: 6,
    colors: {
        cobalt: [
            "#eef4ff",
            "#dce7ff",
            "#b9d0ff",
            "#8fb3ff",
            "#6b9cff",
            "#4980f2",
            "#2f62de",
            "#2352cb",
            "#1b3fa3",
            "#16327e",
        ],
        dark: [
            "#edf2f8",
            "#cad8e8",
            "#a6b8ce",
            "#849bb6",
            "#4e647f",
            "#263b54",
            "#182940",
            "#111e2f",
            "#0d1929",
            "#0a1320",
        ],
    },
    defaultRadius: "md",
    fontFamily:
        '"Instrument Sans Variable", "Instrument Sans", ui-sans-serif, system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif',
    fontFamilyMonospace:
        '"Instrument Sans Variable", "Instrument Sans", ui-sans-serif, system-ui, sans-serif',
    headings: {
        fontFamily:
            '"Instrument Sans Variable", "Instrument Sans", ui-sans-serif, system-ui, sans-serif',
        fontWeight: "650",
    },
    components: {
        Button: { defaultProps: { radius: "md" } },
        ActionIcon: { defaultProps: { radius: "md" } },
        Modal: {
            defaultProps: {
                radius: "16px",
                centered: true,
                overlayProps: { backgroundOpacity: 0.62, blur: 5 },
            },
        },
        Drawer: {
            defaultProps: {
                position: "right",
                overlayProps: { backgroundOpacity: 0.56, blur: 4 },
            },
        },
        Notifications: { defaultProps: { radius: "md" } },
    },
});

createRoot(document.getElementById("root")!).render(
    <StrictMode>
        <MantineProvider
            theme={theme}
            defaultColorScheme="dark"
            forceColorScheme="dark"
        >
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
