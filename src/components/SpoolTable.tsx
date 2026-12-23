import type { Spool } from "../types";
import { SpoolRow } from "./SpoolRow";

interface SpoolTableProps {
    spools: Spool[];
    balanceBySpool: Map<string, number>;
    onEdit: (spool: Spool) => void;
    onArchive: (spool: Spool) => void;
    label?: string;
}

export function SpoolTable({
    spools,
    balanceBySpool,
    onEdit,
    onArchive,
    label = "Filament spools",
}: SpoolTableProps) {
    return (
        <div className="table-wrap">
            <table className="data-table spool-table">
                <caption className="sr-only">{label}</caption>
                <thead>
                    <tr>
                        <th scope="col">Filament</th>
                        <th scope="col">Remaining</th>
                        <th scope="col">Status</th>
                        <th scope="col">
                            <span className="sr-only">Actions</span>
                        </th>
                    </tr>
                </thead>
                <tbody>
                    {spools.map((spool) => (
                        <SpoolRow
                            key={spool.id}
                            spool={spool}
                            balance={balanceBySpool.get(spool.id) ?? 0}
                            onEdit={() => onEdit(spool)}
                            onArchive={() => onArchive(spool)}
                        />
                    ))}
                </tbody>
            </table>
        </div>
    );
}
