import { Center, Loader } from "@mantine/core";
import { lazy, Suspense } from "react";
import { Navigate, Route, Routes } from "react-router-dom";

import { AppLayout } from "./components/AppLayout";

const DashboardPage = lazy(() =>
    import("./pages/DashboardPage").then((module) => ({
        default: module.DashboardPage,
    })),
);
const FilamentsPage = lazy(() =>
    import("./pages/FilamentsPage").then((module) => ({
        default: module.FilamentsPage,
    })),
);
const AmsPage = lazy(() =>
    import("./pages/AmsPage").then((module) => ({
        default: module.AmsPage,
    })),
);
const FilamentDetailPage = lazy(() =>
    import("./pages/FilamentDetailPage").then((module) => ({
        default: module.FilamentDetailPage,
    })),
);
const HistoryPage = lazy(() =>
    import("./pages/HistoryPage").then((module) => ({
        default: module.HistoryPage,
    })),
);
const AnalysisPage = lazy(() =>
    import("./pages/AnalysisPage").then((module) => ({
        default: module.AnalysisPage,
    })),
);
const SettingsPage = lazy(() =>
    import("./pages/SettingsPage").then((module) => ({
        default: module.SettingsPage,
    })),
);

function App() {
    return (
        <Suspense
            fallback={
                <Center mih="100vh">
                    <Loader aria-label="Loading page" />
                </Center>
            }
        >
            <Routes>
                <Route element={<AppLayout />}>
                    <Route index element={<DashboardPage />} />
                    <Route path="filaments" element={<FilamentsPage />} />
                    <Route path="ams" element={<AmsPage />} />
                    <Route
                        path="filaments/:spoolId"
                        element={<FilamentDetailPage />}
                    />
                    <Route path="history" element={<HistoryPage />} />
                    <Route path="analysis" element={<AnalysisPage />} />
                    <Route path="settings" element={<SettingsPage />} />
                    <Route
                        path="data"
                        element={<Navigate to="/settings" replace />}
                    />
                </Route>
                <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
        </Suspense>
    );
}

export default App;
