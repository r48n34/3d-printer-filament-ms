import {
    IconDatabase,
    IconDisc,
    IconGauge,
    IconHistory,
    IconShieldLock,
} from "@tabler/icons-react";
import { useEffect } from "react";
import { NavLink, Outlet, useLocation } from "react-router-dom";

import { BrandMark } from "./BrandMark";

const LINKS = [
    { to: "/", label: "Overview", icon: IconGauge },
    { to: "/filaments", label: "Filaments", icon: IconDisc },
    { to: "/history", label: "History", icon: IconHistory },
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
                <div className="sidebar-orbit" aria-hidden="true" />
                <NavLink to="/" className="brand" aria-label="Spoolbook home">
                    <BrandMark />
                    <span className="brand-copy">
                        <span className="brand-name">Spoolbook</span>
                        <span className="brand-sub">Filament ledger</span>
                    </span>
                </NavLink>

                <nav className="sidebar-nav" aria-label="Primary navigation">
                    <p className="nav-label">Workspace</p>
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
                                        size={20}
                                        stroke={active ? 2.2 : 1.7}
                                    />
                                    <span>{label}</span>
                                    {active ? (
                                        <span
                                            className="nav-active-dot"
                                            aria-hidden="true"
                                        />
                                    ) : null}
                                </NavLink>
                            );
                        })}
                    </div>
                </nav>

                <div className="sidebar-bottom">
                    <NavLink
                        to="/data"
                        className={`side-link${isActive("/data") ? " is-active" : ""}`}
                        aria-current={isActive("/data") ? "page" : undefined}
                    >
                        <IconDatabase
                            size={20}
                            stroke={isActive("/data") ? 2.2 : 1.7}
                        />
                        <span>Data &amp; backup</span>
                        {isActive("/data") ? (
                            <span
                                className="nav-active-dot"
                                aria-hidden="true"
                            />
                        ) : null}
                    </NavLink>
                    <div className="local-card">
                        <span className="local-card-icon" aria-hidden="true">
                            <IconShieldLock size={18} />
                        </span>
                        <span className="local-card-copy">
                            <strong>Stored on this device</strong>
                            <p>
                                Private by default. Nothing is uploaded or synced.
                            </p>
                            <span className="local-card-status">
                                <span aria-hidden="true" />
                                Local only
                            </span>
                        </span>
                    </div>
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
                <span className="mobile-local">
                    <span aria-hidden="true" />
                    On this device
                </span>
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
                            <Icon size={21} stroke={active ? 2.3 : 1.8} />
                            <span>{label}</span>
                        </NavLink>
                    );
                })}
                <NavLink
                    to="/data"
                    className="mobile-tab"
                    data-active={isActive("/data") || undefined}
                    aria-current={isActive("/data") ? "page" : undefined}
                >
                    <IconDatabase
                        size={21}
                        stroke={isActive("/data") ? 2.3 : 1.8}
                    />
                    <span>Data</span>
                </NavLink>
            </nav>
        </div>
    );
}
