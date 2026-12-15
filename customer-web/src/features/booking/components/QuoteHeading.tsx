import { RentalHeading } from "./RentalLayout";
import { searchReturnPath } from "../quote-selection";

export function QuoteHeading({
  search,
  code,
  valid = false,
  back = true,
}: {
  search: string;
  code?: string;
  valid?: boolean;
  back?: boolean;
}) {
  return (
    <RentalHeading
      id="quote-title"
      title="Báo giá"
      code={code}
      back={
        back
          ? { to: searchReturnPath(search), label: "Về trang tìm xe" }
          : undefined
      }
    >
      {valid && (
        <p className="rental-badge" data-tone="ok">
          Còn hiệu lực
        </p>
      )}
    </RentalHeading>
  );
}
