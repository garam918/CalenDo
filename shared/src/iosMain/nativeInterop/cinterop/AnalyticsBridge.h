//
//  ONDAnalytics.h
//  iosApp
//
//  Created by 임가람 on 3/25/26.
//


#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@interface AnalyticsBridge : NSObject
+ (void)logEvent:(NSString *)name parameters:(NSDictionary<NSString *, id> * _Nullable)params;

@end

        NS_ASSUME_NONNULL_END
