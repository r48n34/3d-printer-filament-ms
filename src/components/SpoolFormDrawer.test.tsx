import { MantineProvider } from "@mantine/core";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";

import { db } from "../db";
import { SpoolFormDrawer } from "./SpoolFormDrawer";

afterEach(async () => {
    await db.spools.clear();
});

function renderDrawer(onClose = vi.fn()) {
    render(
        <MantineProvider>
            <SpoolFormDrawer opened onClose={onClose} />
        </MantineProvider>,
    );
    return onClose;
}

describe("SpoolFormDrawer", () => {
    it("offers expanded materials, brand suggestions, color picker, and no currency field", async () => {
        await db.spools.bulkAdd([
            {
                id: "existing-1",
                name: "Existing PLA",
                initialWeightG: 1000,
                material: "PLA",
                brand: "Bambu Lab",
                createdAt: "2026-01-01T00:00:00.000Z",
                updatedAt: "2026-01-01T00:00:00.000Z",
            },
            {
                id: "existing-2",
                name: "Existing PETG",
                initialWeightG: 1000,
                material: "PETG",
                brand: "bambu lab",
                createdAt: "2026-01-02T00:00:00.000Z",
                updatedAt: "2026-01-02T00:00:00.000Z",
            },
            {
                id: "existing-3",
                name: "Existing ASA",
                initialWeightG: 1000,
                material: "ASA",
                brand: "Polymaker",
                createdAt: "2026-01-03T00:00:00.000Z",
                updatedAt: "2026-01-03T00:00:00.000Z",
            },
        ]);

        const user = userEvent.setup();
        const onClose = renderDrawer();

        await user.type(
            screen.getByRole("textbox", { name: /spool name/i }),
            "Carbon Nylon",
        );

        const materialInput = screen.getByRole("combobox", {
            name: /material/i,
        });
        await user.click(materialInput);
        expect(await screen.findByText("PLA-CF")).toBeInTheDocument();
        expect(screen.getByText("Nylon (PA)")).toBeInTheDocument();
        await user.click(screen.getByText("PA-CF"));

        await user.click(screen.getByRole("button", { name: /details/i }));

        expect(
            screen.queryByRole("textbox", { name: /currency/i }),
        ).not.toBeInTheDocument();
        expect(
            screen.getByRole("textbox", { name: /filament color/i }),
        ).toBeInTheDocument();

        const brandInput = screen.getByRole("combobox", { name: /brand/i });
        await user.click(brandInput);
        expect(await screen.findByText("Bambu Lab")).toBeInTheDocument();
        expect(screen.getByText("Polymaker")).toBeInTheDocument();
        await user.click(screen.getByText("Polymaker"));

        const priceInput = screen.getByRole("textbox", {
            name: /purchase price/i,
        });
        await user.type(priceInput, "240");

        await user.click(screen.getByRole("button", { name: /^add spool$/i }));

        await waitFor(async () => {
            const saved = (await db.spools.toArray()).find(
                (item) => item.name === "Carbon Nylon",
            );
            expect(saved).toBeDefined();
            expect(saved?.material).toBe("PA-CF");
            expect(saved?.brand).toBe("Polymaker");
            expect(saved?.purchasePrice).toBe(240);
            expect(saved?.purchaseCurrency).toBeUndefined();
        });
        expect(onClose).toHaveBeenCalledTimes(1);
    });
});
