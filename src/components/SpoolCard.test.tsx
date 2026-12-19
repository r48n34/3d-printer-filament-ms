import { MantineProvider } from "@mantine/core";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";

import type { Spool } from "../types";
import { formatGrams } from "../utils/format";
import { SpoolCard } from "./SpoolCard";

const spool: Spool = {
    id: "spool-1",
    name: "Copper PLA",
    initialWeightG: 1000,
    material: "PLA",
    createdAt: "2026-07-20T10:00:00.000Z",
    updatedAt: "2026-07-20T10:00:00.000Z",
};

describe("SpoolCard", () => {
    it("opens spool details by click and keyboard", async () => {
        const user = userEvent.setup();
        const onOpen = vi.fn();

        render(
            <MantineProvider>
                <SpoolCard
                    spool={spool}
                    balance={820}
                    onOpen={onOpen}
                    onEdit={() => undefined}
                    onArchive={() => undefined}
                />
            </MantineProvider>,
        );

        const card = screen.getByRole("link", {
            name: /view details for copper pla/i,
        });
        await user.click(card);
        expect(onOpen).toHaveBeenCalledTimes(1);

        card.focus();
        await user.keyboard("{Enter}");
        expect(onOpen).toHaveBeenCalledTimes(2);
    });

    it("keeps card actions separate from navigation", async () => {
        const user = userEvent.setup();
        const onOpen = vi.fn();

        render(
            <MantineProvider>
                <SpoolCard
                    spool={spool}
                    balance={820}
                    onOpen={onOpen}
                    onEdit={() => undefined}
                    onArchive={() => undefined}
                />
            </MantineProvider>,
        );

        await user.click(
            screen.getByRole("button", { name: /actions for copper pla/i }),
        );
        expect(onOpen).not.toHaveBeenCalled();
    });

    it("shows topped-up stock above 100% without overfilling the meter", () => {
        render(
            <MantineProvider>
                <SpoolCard
                    spool={spool}
                    balance={1250}
                    onEdit={() => undefined}
                    onArchive={() => undefined}
                />
            </MantineProvider>,
        );

        const gauge = screen.getByRole("progressbar", {
            name: /copper pla remaining filament/i,
        });
        expect(screen.getByText("125%")).toBeInTheDocument();
        expect(screen.getByText("of start")).toBeInTheDocument();
        expect(screen.queryByText("100%")).not.toBeInTheDocument();
        expect(gauge).toHaveAttribute("aria-valuenow", "100");
        expect(gauge).toHaveAttribute(
            "aria-valuetext",
            `Recorded balance ${formatGrams(1250)}, 125% of starting weight`,
        );
        expect(gauge.querySelector(".spool-meter-fill")).not.toBeNull();
    });

    it("shows an overdrawn balance without drawing a meter fill", () => {
        render(
            <MantineProvider>
                <SpoolCard
                    spool={spool}
                    balance={-125}
                    onEdit={() => undefined}
                    onArchive={() => undefined}
                />
            </MantineProvider>,
        );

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
        expect(gauge.querySelector(".spool-meter-fill")).toBeNull();
    });
});
