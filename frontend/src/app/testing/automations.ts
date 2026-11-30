import { HttpTestingController } from '@angular/common/http/testing';
import { BitbucketAutomation, JenkinsAutomation } from '../core/models';
import { bitbucketAutomation, noJenkinsAutomation } from './fixtures';

/**
 * Answers what a page asks about the automations when it opens: Bitbucket is set up, so the
 * sources can be read, and Jenkins is not, so jobs are asked of the administrator, unless told
 * otherwise. A page that does not ask about one of them is not answered for it.
 */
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
