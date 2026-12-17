import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ContextScope, scopeParams } from '@common/context/oneview-context';
import {
  ProductApolloId,
  QualityApplication,
  QualityApplicationDashboard,
  QualityApplicationRequest,
  QualityBusinessService,
  QualityBusinessServiceDashboard,
  QualityBusinessServiceRequest,
  QualityDashboard,
  QualityDefaults,
  QualityDefaultsRequest,
  QualityGrafanaRequest,
  QualityGrafanaSettings,
  QualityRange,
  QualitySummary,
} from './qa-models';

@Injectable({ providedIn: 'root' })
export class QualityApi {
  private readonly http = inject(HttpClient);

  dashboard(range: QualityRange, lineOfBusiness?: string | null): Observable<QualityDashboard> {
    return this.http.get<QualityDashboard>('/api/qa/dashboard', {
      params: lineOfBusiness ? { range, lineOfBusiness } : { range },
    });
  }

  businessService(
    departmentId: number,
    range: QualityRange,
  ): Observable<QualityBusinessServiceDashboard> {
    return this.http.get<QualityBusinessServiceDashboard>(
      `/api/qa/dashboard/business-services/${departmentId}`,
      { params: { range } },
    );
  }

  applicationDashboard(
    productId: number,
    range: QualityRange,
  ): Observable<QualityApplicationDashboard> {
    return this.http.get<QualityApplicationDashboard>(
      `/api/qa/dashboard/applications/${productId}`,
      { params: { range } },
    );
  }

  summary(scope?: ContextScope | null): Observable<QualitySummary> {
    return this.http.get<QualitySummary>('/api/qa/summary', { params: scopeParams(scope) });
  }

  defaults(): Observable<QualityDefaults> {
    return this.http.get<QualityDefaults>('/api/qa/defaults');
  }

  changeDefaults(request: QualityDefaultsRequest): Observable<QualityDefaults> {
    return this.http.put<QualityDefaults>('/api/qa/defaults', request);
  }

  applications(): Observable<QualityApplication[]> {
    return this.http.get<QualityApplication[]>('/api/qa/applications');
  }

  application(productId: number): Observable<QualityApplication> {
    return this.http.get<QualityApplication>(`/api/qa/applications/${productId}`);
  }

  change(productId: number, request: QualityApplicationRequest): Observable<QualityApplication> {
    return this.http.put<QualityApplication>(`/api/qa/applications/${productId}`, request);
  }

  businessServices(): Observable<QualityBusinessService[]> {
    return this.http.get<QualityBusinessService[]>('/api/qa/business-services');
  }

  changeBusinessService(
    departmentId: number,
    request: QualityBusinessServiceRequest,
  ): Observable<QualityBusinessService> {
    return this.http.put<QualityBusinessService>(
      `/api/qa/business-services/${departmentId}`,
      request,
    );
  }

  grafana(): Observable<QualityGrafanaSettings> {
    return this.http.get<QualityGrafanaSettings>('/api/qa/grafana');
  }

  changeGrafana(request: QualityGrafanaRequest): Observable<QualityGrafanaSettings> {
    return this.http.put<QualityGrafanaSettings>('/api/qa/grafana', request);
  }

  changeApolloId(productId: number, apolloId: string | null): Observable<ProductApolloId> {
    return this.http.put<ProductApolloId>(`/api/products/${productId}/apollo-id`, { apolloId });
  }
}
