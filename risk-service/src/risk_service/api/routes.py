from fastapi import APIRouter

from risk_service.api.schemas import AssessRequest, AssessResponse
from risk_service.domain.risk import Line, assess

router = APIRouter(prefix="/risk", tags=["risk"])


@router.post("/assess", response_model=AssessResponse, response_model_by_alias=True)
def assess_order(request: AssessRequest) -> AssessResponse:
    lines = [Line(l.product_id, l.quantity, l.unit_price) for l in request.lines]
    result = assess(lines)
    return AssessResponse(score=result.score, level=result.level, reasons=list(result.reasons))
