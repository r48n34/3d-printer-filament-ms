import {
    IconChartBar,
    IconDisc,
    IconHistory,
    IconLayersSubtract,
    IconLayoutDashboard,
    IconLock,
    IconSettings,
} from "@tabler/icons-react";
import { useEffect } from "react";
import { NavLink, Outlet, useLocation } from "react-router-dom";

import { BrandMark } from "./BrandMark";

const LINKS = [
    { to: "/", label: "Overview", icon: IconLayoutDashboard },
    { to: "/filaments", label: "Filaments", icon: IconDisc },
    { to: "/ams", label: "AMS", icon: IconLayersSubtract },
    { to: "/history", label: "History", icon: IconHistory },
    { to: "/analysis", label: "Analysis", icon: IconChartBar },
    { to: "/settings", label: "Settings", icon: IconSettings },
];

export function AppLayout() {
    const location = useLocation();
    const isActive = (to: string) =>
        to === "/"
            ? location.pathname === "/"
            : location.pathname.startsWith(to);

    useEffect(() => {
        window.scrollTo({ top: 0, left: 0, behavior: "instant" });
    }, [location.pathname]);

    return (
        <div className="app-frame">
            <aside className="sidebar">
                <NavLink to="/" className="brand" aria-label="Spoolbook home">
                    <BrandMark />
                    <span className="brand-name">Spoolbook</span>
                </NavLink>

                <nav className="sidebar-nav" aria-label="Primary navigation">
                    <div className="nav-list">
                        {LINKS.map(({ to, label, icon: Icon }) => {
                            const active = isActive(to);
                            return (
                                <NavLink
                                    key={to}
                                    to={to}
                                    end={to === "/"}
                                    className={`side-link${active ? " is-active" : ""}`}
                                    aria-current={active ? "page" : undefined}
                                >
                                    <Icon
                                        size={19}
                                        stroke={active ? 2.1 : 1.8}
                                    />
                                    <span>{label}</span>
                                </NavLink>
                            );
                        })}
                    </div>
                </nav>

                <div className="sidebar-note">
                    <IconLock size={15} aria-hidden="true" />
                    <span>Saved on this device</span>
                </div>
            </aside>

            <header className="mobile-topbar">
                <NavLink
                    to="/"
                    className="mobile-brand"
                    aria-label="Spoolbook home"
                >
                    <BrandMark size="small" />
                    <span>Spoolbook</span>
                </NavLink>
            </header>

            <main className="main-shell">
                <div className="main-inner">
                    <Outlet />
                </div>
            </main>

            <nav className="mobile-dock" aria-label="Main navigation">
                {LINKS.map(({ to, label, icon: Icon }) => {
                    const active = isActive(to);
                    return (
                        <NavLink
                            key={to}
                            to={to}
                            end={to === "/"}
                            className="mobile-tab"
                            data-active={active || undefined}
                            aria-current={active ? "page" : undefined}
                        >
                            <Icon size={20} stroke={active ? 2.2 : 1.8} />
                            <span>{label}</span>
                        </NavLink>
                    );
                })}
            </nav>
        </div>
    );
}
