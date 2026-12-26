import { MantineProvider } from "@mantine/core";
import { ModalsProvider } from "@mantine/modals";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";

import { db } from "../db";
import type { Spool } from "../types";
import { PrintFormDrawer } from "./PrintFormDrawer";

const spool: Spool = {
    id: "test-spool",
    name: "Copper PLA",
    initialWeightG: 1000,
    material: "PLA",
    purchasePrice: 200,
    purchaseCurrency: "HKD",
    createdAt: "2026-07-20T10:00:00.000Z",
    updatedAt: "2026-07-20T10:00:00.000Z",
};

afterEach(async () => {
    await db.prints.clear();
});

function renderDrawer(onClose = vi.fn()) {
    render(
        <MantineProvider>
            <ModalsProvider>
                <PrintFormDrawer
                    opened
                    onClose={onClose}
                    spools={[spool]}
                    prints={[]}
                    adjustments={[]}
                    initialSpoolId={spool.id}
                    lockSpool
                />
            </ModalsProvider>
        </MantineProvider>,
    );
    return onClose;
}

describe("PrintFormDrawer", () => {
    it("validates required fields before saving", async () => {
        const user = userEvent.setup();
        renderDrawer();

        await user.click(screen.getByRole("button", { name: /^log print$/i }));

        expect(
            await screen.findByText(/enter what you printed/i),
        ).toBeInTheDocument();
        expect(screen.getByText(/enter grams per item/i)).toBeInTheDocument();
        expect(await db.prints.count()).toBe(0);
    });

    it("logs a print with live totals and optional fields available", async () => {
        const user = userEvent.setup();
        const onClose = renderDrawer();

        await user.type(
            screen.getByRole("textbox", { name: /project/i }),
            "Apple",
        );
        const quantity = screen.getByRole("textbox", { name: /quantity/i });
        await user.clear(quantity);
        await user.type(quantity, "2");
        await user.type(
            screen.getByRole("textbox", { name: /grams per item/i }),
            "13",
        );
        expect(screen.getByText("5.20")).toBeInTheDocument();
        expect(screen.queryByText(/HKD|HK\$/i)).not.toBeInTheDocument();

        expect(
            screen.queryByRole("textbox", { name: /notes/i }),
        ).not.toBeInTheDocument();
        await user.click(screen.getByRole("button", { name: /more options/i }));
        expect(
            screen.getByRole("textbox", { name: /notes/i }),
        ).toBeInTheDocument();

        await user.click(screen.getByRole("button", { name: /^log print$/i }));

        await waitFor(async () => {
            const records = await db.prints.toArray();
            expect(records).toHaveLength(1);
            expect(records[0]).toMatchObject({
                spoolId: spool.id,
                projectName: "Apple",
                quantity: 2,
                gramsPerItem: 13,
            });
        });
        expect(onClose).toHaveBeenCalledTimes(1);
    });

    it("requires confirmation before saving a negative balance", async () => {
        const user = userEvent.setup();
        renderDrawer();

        await user.type(
            screen.getByRole("textbox", { name: /project/i }),
            "Oversized model",
        );
        await user.type(
            screen.getByRole("textbox", { name: /grams per item/i }),
            "1200",
        );
        expect(
            await screen.findByText(/this will leave copper pla below zero/i),
        ).toBeInTheDocument();

        await user.click(screen.getByRole("button", { name: /^log print$/i }));
        const dialog = await screen.findByRole("dialog", {
            name: /this spool will go below zero/i,
        });
        expect(await db.prints.count()).toBe(0);

        await user.click(
            within(dialog).getByRole("button", { name: /^log print$/i }),
        );
        await waitFor(async () => {
            expect(await db.prints.count()).toBe(1);
        });
    });
});
