import { MantineProvider } from "@mantine/core";
import { ModalsProvider } from "@mantine/modals";
import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import { afterEach, describe, expect, it } from "vitest";

import { db } from "../db";
import { DashboardPage } from "./DashboardPage";

afterEach(async () => {
    await db.spools.clear();
});

describe("DashboardPage", () => {
    it("opens directly on the active filament list without a stock summary card", async () => {
        await db.spools.put({
            id: "active-spool",
            name: "Copper PLA",
            initialWeightG: 1000,
            material: "PLA",
            createdAt: "2026-07-20T10:00:00.000Z",
            updatedAt: "2026-07-20T10:00:00.000Z",
        });

        render(
            <MantineProvider>
                <ModalsProvider>
                    <MemoryRouter>
                        <DashboardPage />
                    </MemoryRouter>
                </ModalsProvider>
            </MantineProvider>,
        );

        expect(
            await screen.findByRole("link", {
                name: /view details for copper pla/i,
            }),
        ).toBeInTheDocument();
        expect(screen.queryByText(/filament on hand/i)).not.toBeInTheDocument();
        expect(
            screen.getByRole("button", { name: /add spool/i }),
        ).toBeInTheDocument();
        expect(
            screen.getByRole("button", { name: /log print/i }),
        ).toBeInTheDocument();
    });

    it("guides users to restore or add a spool when only archived spools remain", async () => {
        await db.spools.put({
            id: "archived-spool",
            name: "Old PETG",
            initialWeightG: 1000,
            material: "PETG",
            archivedAt: "2026-07-21T10:00:00.000Z",
            createdAt: "2026-07-20T10:00:00.000Z",
            updatedAt: "2026-07-21T10:00:00.000Z",
        });

        render(
            <MantineProvider>
                <ModalsProvider>
                    <MemoryRouter>
                        <DashboardPage />
                    </MemoryRouter>
                </ModalsProvider>
            </MantineProvider>,
        );

        expect(
            await screen.findByRole("heading", { name: /no active spools/i }),
        ).toBeInTheDocument();
        expect(
            screen.getByText(
                /restore an archived spool from filaments or add a new one/i,
            ),
        ).toBeInTheDocument();
        expect(
            screen.getByRole("button", { name: /add spool/i }),
        ).toBeInTheDocument();
    });
});
