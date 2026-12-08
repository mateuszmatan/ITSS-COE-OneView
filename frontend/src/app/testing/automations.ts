import { HttpTestingController } from '@angular/common/http/testing';
import { BitbucketAutomation, JenkinsAutomation } from '../core/models';
import { bitbucketAutomation, noJenkinsAutomation } from './fixtures';

export function answerAutomations(
  http: HttpTestingController,
  stored: { bitbucket?: BitbucketAutomation; jenkins?: JenkinsAutomation } = {},
): void {
  http
    .match('/api/bitbucket-automation')
    .forEach((request) => request.flush(stored.bitbucket ?? bitbucketAutomation()));
  http
    .match('/api/jenkins-automation')
    .forEach((request) => request.flush(stored.jenkins ?? noJenkinsAutomation()));
}
