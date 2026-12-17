import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from '@common/core/app-config';
import { agileViewAsInterceptor } from './app/agile/agile-viewer';
import { App } from './app/app';
import { routes } from './app/app.routes';

bootstrapApplication(App, appConfig('ITSS COE OneView', routes, [agileViewAsInterceptor])).catch(
  (err) => console.error(err),
);
