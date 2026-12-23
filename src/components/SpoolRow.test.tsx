import { MantineProvider } from "@mantine/core";
import { fireEvent, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { describe, expect, it, vi } from "vitest";

import type { Spool } from "../types";
import { formatGrams } from "../utils/format";
import { SpoolRow } from "./SpoolRow";

const spool: Spool = {
    id: "spool-1",
    name: "Copper PLA",
    initialWeightG: 1000,
    material: "PLA",
    createdAt: "2026-07-20T10:00:00.000Z",
    updatedAt: "2026-07-20T10:00:00.000Z",
};

function renderRow(
    balance: number,
    handlers: { onEdit?: () => void; onArchive?: () => void } = {},
) {
    return render(
        <MantineProvider>
            <MemoryRouter initialEntries={["/filaments"]}>
                <Routes>
                    <Route
                        path="/filaments"
                        element={
                            <table>
                                <tbody>
                                    <SpoolRow
                                        spool={spool}
                                        balance={balance}
                                        onEdit={
                                            handlers.onEdit ?? (() => undefined)
                                        }
                                        onArchive={
                                            handlers.onArchive ??
                                            (() => undefined)
                                        }
                                    />
                                </tbody>
                            </table>
                        }
                    />
                    <Route
                        path="/filaments/:spoolId"
                        element={<p>Spool detail page</p>}
                    />
                </Routes>
            </MemoryRouter>
        </MantineProvider>,
    );
}

describe("SpoolRow", () => {
    it("opens the spool from its name link", async () => {
        const user = userEvent.setup();
        renderRow(820);

        const link = screen.getByRole("link", {
            name: /view details for copper pla/i,
        });
        expect(link).toHaveAttribute("href", "/filaments/spool-1");

        await user.click(link);
        expect(screen.getByText("Spool detail page")).toBeInTheDocument();
    });

    it("keeps row menu actions separate from navigation", async () => {
        const user = userEvent.setup();
        const onEdit = vi.fn();
        const onArchive = vi.fn();
        renderRow(820, { onEdit, onArchive });

        await user.click(
            screen.getByRole("button", { name: /actions for copper pla/i }),
        );
        expect(screen.queryByText("Spool detail page")).not.toBeInTheDocument();

        const editItem = await screen.findByRole("menuitem", {
            name: /edit spool/i,
            hidden: true,
        });
        fireEvent.click(editItem);
        expect(onEdit).toHaveBeenCalledTimes(1);
        expect(onArchive).not.toHaveBeenCalled();
    });

    it("shows topped-up stock above 100% without overfilling the meter", () => {
        renderRow(1250);

        const gauge = screen.getByRole("progressbar", {
            name: /copper pla remaining filament/i,
        });
        expect(screen.getByText("125%")).toBeInTheDocument();
        expect(screen.queryByText("100%")).not.toBeInTheDocument();
        expect(gauge).toHaveAttribute("aria-valuenow", "100");
        expect(gauge).toHaveAttribute(
            "aria-valuetext",
            `Recorded balance ${formatGrams(1250)}, 125% of starting weight`,
        );
        expect(gauge.querySelector(".stock-meter-fill")).not.toBeNull();
    });

    it("shows an overdrawn balance without drawing a meter fill", () => {
        renderRow(-125);

        const gauge = screen.getByRole("progressbar", {
            name: /copper pla remaining filament/i,
        });
        expect(screen.getByText("−13%")).toBeInTheDocument();
        expect(screen.getByText("Below zero")).toBeInTheDocument();
        expect(gauge).toHaveAttribute("aria-valuenow", "0");
        expect(gauge).toHaveAttribute(
            "aria-valuetext",
            `Recorded balance ${formatGrams(-125)}, −13% of starting weight`,
        );
        expect(gauge.querySelector(".stock-meter-fill")).toBeNull();
    });
});
