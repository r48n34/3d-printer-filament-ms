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
            "#f1f5ff",
            "#e2eaff",
            "#c8d8ff",
            "#a4beff",
            "#7c9df5",
            "#537ee9",
            "#2556d8",
            "#1c46bb",
            "#183a97",
            "#172f76",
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
                overlayProps: { backgroundOpacity: 0.36, blur: 3 },
            },
        },
        Drawer: {
            defaultProps: {
                position: "right",
                overlayProps: { backgroundOpacity: 0.3, blur: 2 },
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
