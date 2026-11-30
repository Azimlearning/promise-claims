import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { ExposureRow, Report, RiskRow, WorkloadRow } from './api-types';

/** One method per operation in contracts/openapi-insights.yaml. */
@Injectable({ providedIn: 'root' })
export class InsightsApi {
  private readonly http = inject(HttpClient);

  getExposure(): Observable<Report<ExposureRow>> {
    return this.http.get<Report<ExposureRow>>('/api/insights/exposure');
  }

  getWorkload(): Observable<Report<WorkloadRow>> {
    return this.http.get<Report<WorkloadRow>>('/api/insights/workload');
  }

  getPromisesAtRisk(withinDays: number): Observable<Report<RiskRow>> {
    return this.http.get<Report<RiskRow>>('/api/insights/promises-at-risk', { params: { withinDays } });
  }
}
